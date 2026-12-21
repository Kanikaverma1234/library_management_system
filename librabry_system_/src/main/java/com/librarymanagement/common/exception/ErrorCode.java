package com.librarymanagement.common.exception;

public enum ErrorCode {
    VALIDATION_ERROR("Validation failed"),
    NOT_FOUND("Resource not found"),
    UNAUTHORIZED("Unauthorized access"),
    FORBIDDEN("Forbidden access"),
    CONFLICT("Conflict detected"),
    DUPLICATE("Duplicate resource"),
    BAD_REQUEST("Bad request"),
    INTERNAL_SERVER_ERROR("Internal server error"),
    FILE_UPLOAD_ERROR("File upload failed");

    private final String defaultMessage;

    ErrorCode(String defaultMessage) {
        this.defaultMessage = defaultMessage;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
