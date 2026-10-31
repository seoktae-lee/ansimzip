package kr.ansimzip.common.error;

/** 검증 실패 칸 하나. 화면은 {@code field} 칸을 빨간 테두리로 그린다. */
public record FieldErrorDto(String field, Reason reason) {

    public enum Reason {
        REQUIRED,
        INVALID_FORMAT,
        OUT_OF_RANGE,
        TOO_LONG
    }
}
