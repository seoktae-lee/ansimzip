package kr.ansimzip.registry.parser;

import kr.ansimzip.common.error.ErrorCode;

/** {@code REGISTRY_NOT_PDF} · {@code REGISTRY_NO_TEXT} · {@code REGISTRY_NOT_REGISTRY} 중 하나. */
public class RegistryParseException extends RuntimeException {

    private final ErrorCode errorCode;

    public RegistryParseException(ErrorCode errorCode) {
        super(errorCode.name());
        this.errorCode = errorCode;
    }

    public RegistryParseException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.name(), cause);
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}
