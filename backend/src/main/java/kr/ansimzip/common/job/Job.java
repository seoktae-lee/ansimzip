package kr.ansimzip.common.job;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.IntStream;
import kr.ansimzip.common.error.ErrorCode;
import tools.jackson.databind.JsonNode;

/**
 * Redis 에 저장되는 작업 한 건. 바뀔 때마다 새 레코드를 만들어 통째로 덮어쓴다(한 작업은 한 스레드만 고치므로 경쟁 없음).
 *
 * @param ownerId 로그인 사용자의 작업이면 그 id. 비로그인 작업은 null (jobId 를 아는 사람만 조회)
 */
public record Job(
        String jobId,
        JobType type,
        JobStatus status,
        List<Step> steps,
        Long resultId,
        JsonNode result,
        Error error,
        Long ownerId,
        OffsetDateTime createdAt) {

    public record Step(String code, JobStatus status) {}

    public record Error(String code) {}

    static Job pending(
            String jobId, JobType type, List<String> stepCodes, Long ownerId, OffsetDateTime now) {
        List<Step> steps = stepCodes.stream().map(c -> new Step(c, JobStatus.PENDING)).toList();
        return new Job(jobId, type, JobStatus.PENDING, steps, null, null, null, ownerId, now);
    }

    Job running() {
        return new Job(jobId, type, JobStatus.RUNNING, steps, null, null, null, ownerId, createdAt);
    }

    /** 이 단계를 RUNNING 으로, 그 앞 단계는 모두 DONE 으로 */
    Job startStep(String code) {
        int index = indexOf(code);
        List<Step> next =
                IntStream.range(0, steps.size())
                        .mapToObj(
                                i ->
                                        new Step(
                                                steps.get(i).code(),
                                                i < index
                                                        ? JobStatus.DONE
                                                        : i == index
                                                                ? JobStatus.RUNNING
                                                                : steps.get(i).status()))
                        .toList();
        return new Job(jobId, type, status, next, null, null, null, ownerId, createdAt);
    }

    Job done(Long resultId, JsonNode result) {
        List<Step> allDone = steps.stream().map(s -> new Step(s.code(), JobStatus.DONE)).toList();
        return new Job(
                jobId, type, JobStatus.DONE, allDone, resultId, result, null, ownerId, createdAt);
    }

    /** 실패하면 진행 중이던 단계를 FAILED 로 표시한다(로딩 화면이 어느 단계에서 멈췄는지 보여줄 수 있게). */
    Job failed(ErrorCode code) {
        List<Step> marked =
                steps.stream()
                        .map(
                                s ->
                                        s.status() == JobStatus.RUNNING
                                                ? new Step(s.code(), JobStatus.FAILED)
                                                : s)
                        .toList();
        return new Job(
                jobId,
                type,
                JobStatus.FAILED,
                marked,
                null,
                null,
                new Error(code.name()),
                ownerId,
                createdAt);
    }

    private int indexOf(String code) {
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).code().equals(code)) {
                return i;
            }
        }
        throw new IllegalArgumentException("등록하지 않은 단계: " + code);
    }
}
