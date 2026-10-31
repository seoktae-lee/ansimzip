package kr.ansimzip.common.job;

import kr.ansimzip.common.error.ErrorCode;

public enum JobType {
    REGISTRY_CHECK(ErrorCode.REGISTRY_PARSE_FAILED),
    SCHEDULE_EXTRACTION(ErrorCode.EXTRACTION_FAILED),
    CLAUSE_CHECK(ErrorCode.CLAUSE_CHECK_FAILED);

    /** 작업 코드가 예상 못 한 예외로 죽었을 때 job {@code error.code} 로 내보낼 값 */
    private final ErrorCode defaultFailure;

    JobType(ErrorCode defaultFailure) {
        this.defaultFailure = defaultFailure;
    }

    public ErrorCode defaultFailure() {
        return defaultFailure;
    }
}
