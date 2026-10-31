package kr.ansimzip.common.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.time.ClockConfig;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class JobServiceTest {

    private final InMemoryJobStore store = new InMemoryJobStore();
    private final JobService jobService =
            new JobService(
                    store,
                    Runnable::run, // 테스트에서는 같은 스레드에서 바로 실행
                    Clock.fixed(Instant.parse("2026-11-01T00:00:00Z"), ClockConfig.SEOUL),
                    JsonMapper.builder().build());

    record Candidates(boolean isEmpty, List<String> candidates) {}

    @Test
    void 저장_안_하는_결과는_result로_나간다() {
        String jobId =
                jobService.submit(
                        JobType.SCHEDULE_EXTRACTION,
                        7L,
                        List.of(),
                        ctx -> JobResult.body(new Candidates(false, List.of("c1"))));

        Job job = jobService.get(jobId, 7L);
        assertThat(job.status()).isEqualTo(JobStatus.DONE);
        assertThat(job.result().get("isEmpty").asBoolean()).isFalse();
        assertThat(job.result().get("candidates").get(0).asString()).isEqualTo("c1");
        assertThat(job.resultId()).isNull();
    }

    @Test
    void 단계를_차례로_진행하고_끝나면_모두_DONE() {
        List<List<JobStatus>> snapshots = new ArrayList<>();
        String jobId =
                jobService.submit(
                        JobType.REGISTRY_CHECK,
                        null,
                        List.of("ADDRESS", "OWNERSHIP", "MORTGAGE"),
                        ctx -> {
                            ctx.startStep("ADDRESS");
                            ctx.startStep("MORTGAGE");
                            snapshots.add(statuses(store.find(ctx.jobId()).orElseThrow()));
                            return JobResult.saved(41L);
                        });

        assertThat(snapshots.getFirst())
                .containsExactly(JobStatus.DONE, JobStatus.DONE, JobStatus.RUNNING);
        Job job = jobService.get(jobId, null);
        assertThat(job.resultId()).isEqualTo(41L);
        assertThat(statuses(job)).containsOnly(JobStatus.DONE);
    }

    @Test
    void JobFailedException은_그_코드로_실패() {
        String jobId =
                jobService.submit(
                        JobType.REGISTRY_CHECK,
                        null,
                        List.of("ADDRESS"),
                        ctx -> {
                            ctx.startStep("ADDRESS");
                            throw new JobFailedException(ErrorCode.REGISTRY_NO_TEXT);
                        });

        Job job = jobService.get(jobId, null);
        assertThat(job.status()).isEqualTo(JobStatus.FAILED);
        assertThat(job.error().code()).isEqualTo("REGISTRY_NO_TEXT");
        assertThat(job.steps().getFirst().status()).isEqualTo(JobStatus.FAILED);
    }

    @Test
    void 예상못한_예외는_작업_유형의_기본_실패_코드() {
        String jobId =
                jobService.submit(
                        JobType.CLAUSE_CHECK,
                        null,
                        List.of(),
                        ctx -> {
                            throw new IllegalStateException("LLM 응답 깨짐");
                        });

        assertThat(jobService.get(jobId, null).error().code()).isEqualTo("CLAUSE_CHECK_FAILED");
    }

    @Test
    void 남의_작업은_403_비로그인은_401() {
        String jobId =
                jobService.submit(
                        JobType.CLAUSE_CHECK, 7L, List.of(), ctx -> JobResult.body(Map.of()));

        assertThatThrownBy(() -> jobService.get(jobId, 8L))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> jobService.get(jobId, null))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ErrorCode.AUTH_REQUIRED);
    }

    @Test
    void 없거나_형식이_틀린_jobId는_JOB_NOT_FOUND() {
        assertThatThrownBy(() -> jobService.get("6f1c2a9e-0000-0000-0000-000000000000", null))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ErrorCode.JOB_NOT_FOUND);
        assertThatThrownBy(() -> jobService.get("not-a-uuid", null))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ErrorCode.JOB_NOT_FOUND);
    }

    private static List<JobStatus> statuses(Job job) {
        return job.steps().stream().map(Job.Step::status).toList();
    }

    private static final class InMemoryJobStore implements JobStore {
        private final Map<String, Job> jobs = new ConcurrentHashMap<>();

        @Override
        public void save(Job job) {
            jobs.put(job.jobId(), job);
        }

        @Override
        public Optional<Job> find(String jobId) {
            return Optional.ofNullable(jobs.get(jobId));
        }
    }
}
