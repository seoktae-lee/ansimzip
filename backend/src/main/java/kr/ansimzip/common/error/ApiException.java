package kr.ansimzip.common.error;

import java.util.List;

/** 컨트롤러·서비스에서 던지면 {@link GlobalExceptionHandler} 가 problem+json 으로 바꾼다. */
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final List<FieldErrorDto> errors;

    public ApiException(ErrorCode code) {
        this(code, code.title(), List.of());
    }

    public ApiException(ErrorCode code, String detail) {
        this(code, detail, List.of());
    }

    public ApiException(ErrorCode code, String detail, Throwable cause) {
        this(code, detail, List.of());
        initCause(cause);
    }

    public ApiException(ErrorCode code, String detail, List<FieldErrorDto> errors) {
        super(detail);
        if (code.isJobOnly()) {
            throw new IllegalArgumentException(code + " 는 job 전용 코드라 HTTP 응답으로 보낼 수 없다");
        }
        this.code = code;
        this.errors = List.copyOf(errors);
    }

    /** 입력 검증 실패 한 칸. 서비스 안에서 검증할 때 쓴다. */
    public static ApiException invalid(String field, FieldErrorDto.Reason reason) {
        return new ApiException(
                ErrorCode.VALIDATION_FAILED,
                field + " " + reason,
                List.of(new FieldErrorDto(field, reason)));
    }

    public ErrorCode getCode() {
        return code;
    }

    public List<FieldErrorDto> getErrors() {
        return errors;
    }
}
