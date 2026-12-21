package com.librarymanagement.common.exception;

public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;

    public ApiException(String message, ErrorCode errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    public ApiException(ErrorCode errorCode) {
        this(errorCode.getDefaultMessage(), errorCode);
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
