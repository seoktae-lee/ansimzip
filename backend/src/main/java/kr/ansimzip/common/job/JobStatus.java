package kr.ansimzip.common.job;

/** 작업 전체와 단계(step) 둘 다 이 값을 쓴다. */
public enum JobStatus {
    PENDING,
    RUNNING,
    DONE,
    FAILED
}
