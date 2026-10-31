package kr.ansimzip.common.job.dto;

import java.util.List;
import kr.ansimzip.common.job.Job;
import kr.ansimzip.common.job.JobStatus;
import kr.ansimzip.common.job.JobType;
import tools.jackson.databind.JsonNode;

/** {@code GET /jobs/{jobId}} 응답. 저장용 {@link Job} 에서 소유자·생성 시각을 뺀 모양. */
public record JobResponse(
        String jobId,
        JobType type,
        JobStatus status,
        List<Job.Step> steps,
        Long resultId,
        JsonNode result,
        Job.Error error) {

    public static JobResponse from(Job job) {
        return new JobResponse(
                job.jobId(),
                job.type(),
                job.status(),
                job.steps(),
                job.resultId(),
                job.result(),
                job.error());
    }
}
