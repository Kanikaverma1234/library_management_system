package com.librarymanagement.common.diagnostics;

import java.time.Instant;

public record DiagnosticStep(
        String stage,
        String operation,
        DiagnosticStatus status,
        Instant startedAt,
        Instant completedAt,
        long durationMs,
        String errorMessage,
        String exceptionClass,
        String sqlState
) {
}
