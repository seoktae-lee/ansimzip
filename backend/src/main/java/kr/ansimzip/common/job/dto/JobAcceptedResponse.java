package kr.ansimzip.common.job.dto;

import kr.ansimzip.common.job.JobStatus;

/** 오래 걸리는 작업을 접수했을 때의 202 본문 {@code { "jobId", "status" }} */
public record JobAcceptedResponse(String jobId, JobStatus status) {

    public static JobAcceptedResponse pending(String jobId) {
        return new JobAcceptedResponse(jobId, JobStatus.PENDING);
    }
}
