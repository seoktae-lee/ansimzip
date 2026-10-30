package kr.ansimzip.common.job;

import kr.ansimzip.common.error.ErrorCode;

/** 작업 본문에서 던지면 job 이 이 코드로 FAILED 가 된다. 예: {@code REGISTRY_NO_TEXT} */
public class JobFailedException extends RuntimeException {

    private final ErrorCode code;

    public JobFailedException(ErrorCode code) {
        this(code, code.title());
    }

    public JobFailedException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode getCode() {
        return code;
    }
}
