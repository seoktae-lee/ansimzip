package kr.ansimzip.common.job;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * 오래 걸리는 작업(등기부 분석 · 카톡 일정 추출 · 특약 대조)을 202 로 받고 폴링하게 하는 공통 틀 (API.md 2-4).
 *
 * <pre>{@code
 * String jobId = jobService.submit(JobType.REGISTRY_CHECK, userId,
 *         List.of("ADDRESS", "OWNERSHIP", "MORTGAGE", "RESTRICTION"),
 *         ctx -> {
 *             ctx.startStep("ADDRESS");
 *             ...
 *             return JobResult.saved(check.getId());
 *         });
 * return ResponseEntity.accepted().body(new JobAcceptedResponse(jobId, JobStatus.PENDING));
 * }</pre>
 */
@Service
public class JobService {

    private static final Logger log = LoggerFactory.getLogger(JobService.class);

    private final JobStore store;
    private final Executor executor;
    private final Clock clock;
    private final JsonMapper jsonMapper;

    public JobService(
            JobStore store,
            @Qualifier("applicationTaskExecutor") Executor executor,
            Clock clock,
            JsonMapper jsonMapper) {
        this.store = store;
        this.executor = executor;
        this.clock = clock;
        this.jsonMapper = jsonMapper;
    }

    /**
     * 작업을 등록하고 바로 jobId 를 돌려준다. 본문은 가상 스레드에서 돈다.
     *
     * @param ownerId 로그인 사용자 id, 비로그인이면 null
     * @param stepCodes 로딩 화면에 보여줄 단계. 없으면 빈 목록
     */
    public String submit(JobType type, Long ownerId, List<String> stepCodes, JobWork work) {
        String jobId = UUID.randomUUID().toString();
        store.save(Job.pending(jobId, type, stepCodes, ownerId, OffsetDateTime.now(clock)));
        executor.execute(() -> run(jobId, work));
        return jobId;
    }

    /** {@code GET /jobs/{jobId}}. 남의 작업은 403, 30분 지났거나 없는 id 는 404. */
    public Job get(String jobId, Long currentUserId) {
        Job job =
                parseUuid(jobId)
                        .flatMap(store::find)
                        .orElseThrow(() -> new ApiException(ErrorCode.JOB_NOT_FOUND));
        if (job.ownerId() != null && !job.ownerId().equals(currentUserId)) {
            throw new ApiException(
                    currentUserId == null ? ErrorCode.AUTH_REQUIRED : ErrorCode.FORBIDDEN);
        }
        return job;
    }

    private void run(String jobId, JobWork work) {
        Job job = load(jobId).running();
        store.save(job);
        JobContext context =
                new JobContext() {
                    @Override
                    public String jobId() {
                        return jobId;
                    }

                    @Override
                    public void startStep(String stepCode) {
                        store.save(load(jobId).startStep(stepCode));
                    }
                };
        try {
            JobResult result = Objects.requireNonNull(work.run(context), "JobResult 가 null");
            store.save(
                    load(jobId)
                            .done(
                                    result.resultId(),
                                    result.body() == null
                                            ? null
                                            : jsonMapper.valueToTree(result.body())));
        } catch (JobFailedException e) {
            log.info("job {} 실패: {}", jobId, e.getCode());
            store.save(load(jobId).failed(e.getCode()));
        } catch (Exception e) {
            log.warn("job {} 예외", jobId, e);
            store.save(load(jobId).failed(job.type().defaultFailure()));
        }
    }

    private Job load(String jobId) {
        return store.find(jobId).orElseThrow(() -> new IllegalStateException("작업이 사라졌다: " + jobId));
    }

    private static Optional<String> parseUuid(String jobId) {
        try {
            return Optional.of(UUID.fromString(jobId).toString());
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
