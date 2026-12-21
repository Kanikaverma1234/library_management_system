package com.librarymanagement.common.exception;

import com.librarymanagement.common.response.ApiResponse;
import com.librarymanagement.common.diagnostics.DashboardRequestTrace;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.stream.Collectors;
import java.util.UUID;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Void>> handleApiException(ApiException ex) {
        HttpStatus status = switch (ex.getErrorCode()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case DUPLICATE, CONFLICT -> HttpStatus.CONFLICT;
            case VALIDATION_ERROR, BAD_REQUEST -> HttpStatus.BAD_REQUEST;
            case FILE_UPLOAD_ERROR -> HttpStatus.UNPROCESSABLE_ENTITY;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };

        return ResponseEntity.status(status)
                .body(errorResponse(ex.getMessage(), ex.getErrorCode().name()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(errorResponse("You are not permitted to access this resource.", ErrorCode.FORBIDDEN.name()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(this::formatFieldError)
                .collect(Collectors.joining(", "));

        return ResponseEntity.badRequest()
                .body(errorResponse(message, ErrorCode.VALIDATION_ERROR.name()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException ex) {
        return ResponseEntity.badRequest()
                .body(errorResponse(ex.getMessage(), ErrorCode.VALIDATION_ERROR.name()));
    }

    @ExceptionHandler({
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class,
            MissingServletRequestPartException.class,
            MissingRequestHeaderException.class
    })
    public ResponseEntity<ApiResponse<Void>> handleInvalidRequest(Exception ex) {
        return ResponseEntity.badRequest()
                .body(errorResponse("Request contains an invalid or missing value.", ErrorCode.BAD_REQUEST.name()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(errorResponse("Uploaded file exceeds the 5 MB limit.", ErrorCode.FILE_UPLOAD_ERROR.name()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(errorResponse("The request conflicts with existing data.", ErrorCode.CONFLICT.name()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneralException(Exception ex) {
        String referenceId = DashboardRequestTrace.requestId();
        if (referenceId == null) {
            referenceId = UUID.randomUUID().toString();
        }
        DashboardRequestTrace.FailureDetails details = DashboardRequestTrace.failureDetails(ex);
        DashboardRequestTrace.Trace trace = DashboardRequestTrace.current();
        logger.error(
                "Unhandled API request error requestId={} path={} libraryId={} roles={} exceptionClass={} rootCauseClass={} sqlState={} errorMessage={}",
                referenceId,
                trace == null ? null : trace.path(),
                trace == null ? null : trace.libraryId(),
                trace == null ? List.of() : trace.roles(),
                details.exceptionClass(),
                details.rootCauseClass(),
                details.sqlState(),
                details.message()
        );
        DashboardRequestTrace.record("Request failure", "Complete dashboard request with HTTP 500", false, ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorResponse("An unexpected error occurred. Reference ID: " + referenceId,
                        ErrorCode.INTERNAL_SERVER_ERROR.name()));
    }

    private ApiResponse<Void> errorResponse(String message, String errorCode) {
        return ApiResponse.error(message, errorCode, DashboardRequestTrace.requestId(),
                DashboardRequestTrace.visibleSnapshot());
    }

    private String formatFieldError(FieldError fieldError) {
        return fieldError.getField() + " " + fieldError.getDefaultMessage();
    }
}
