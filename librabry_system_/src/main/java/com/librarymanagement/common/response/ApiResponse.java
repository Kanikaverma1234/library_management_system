package com.librarymanagement.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.librarymanagement.common.diagnostics.DiagnosticStep;

import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        String errorCode,
        Instant timestamp,
        String requestId,
        List<DiagnosticStep> diagnostics
) {

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, null, Instant.now(), null, null);
    }

    public static <T> ApiResponse<T> success(String message, T data, String requestId, List<DiagnosticStep> diagnostics) {
        return new ApiResponse<>(true, message, data, null, Instant.now(), requestId, diagnostics);
    }

    public static <T> ApiResponse<T> success(T data) {
        return success("Request processed successfully", data);
    }

    public static <T> ApiResponse<T> success(String message) {
        return success(message, null);
    }

    public static <T> ApiResponse<T> error(String message, String errorCode) {
        return new ApiResponse<>(false, message, null, errorCode, Instant.now(), null, null);
    }

    public static <T> ApiResponse<T> error(
            String message,
            String errorCode,
            String requestId,
            List<DiagnosticStep> diagnostics
    ) {
        return new ApiResponse<>(false, message, null, errorCode, Instant.now(), requestId, diagnostics);
    }
}
