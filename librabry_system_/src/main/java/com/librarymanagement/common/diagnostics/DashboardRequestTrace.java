package com.librarymanagement.common.diagnostics;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DashboardRequestTrace {

    private static final ThreadLocal<Trace> CURRENT = new ThreadLocal<>();
    private static final Pattern LIBRARY_PATH =
            Pattern.compile("^/api/libraries/([0-9a-fA-F-]{36})/reports/dashboard$");

    private DashboardRequestTrace() {
    }

    public static Trace begin(String path) {
        return begin(path, null);
    }

    public static Trace begin(String path, String requestedId) {
        String libraryId = libraryIdFrom(path);
        String requestId = requestedId != null && requestedId.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}"
        ) ? requestedId : UUID.randomUUID().toString();
        Trace trace = new Trace(requestId, path, libraryId);
        CURRENT.set(trace);
        return trace;
    }

    public static Trace current() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static String libraryIdFrom(String path) {
        Matcher matcher = LIBRARY_PATH.matcher(path);
        return matcher.matches() ? matcher.group(1) : null;
    }

    public static <T> T run(String stage, String operation, Supplier<T> action) {
        Trace trace = current();
        return trace == null ? action.get() : trace.run(stage, operation, action);
    }

    public static List<DiagnosticStep> visibleSnapshot() {
        Trace trace = current();
        return trace != null && isAuthorizedAdministrator() ? trace.snapshot() : List.of();
    }

    public static String requestId() {
        Trace trace = current();
        return trace == null ? null : trace.requestId();
    }

    public static void record(String stage, String operation, boolean succeeded, Throwable failure) {
        Trace trace = current();
        if (trace != null) {
            trace.record(stage, operation, succeeded, failure);
        }
    }

    public static boolean isAuthorizedAdministrator() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_SUPER_ADMIN") || role.equals("ROLE_LIBRARY_ADMIN"));
    }

    public static FailureDetails failureDetails(Throwable failure) {
        Throwable root = failure;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String sqlState = null;
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException && sqlException.getSQLState() != null) {
                sqlState = sqlException.getSQLState();
                break;
            }
        }
        return new FailureDetails(
                failure.getClass().getName(),
                root.getClass().getName(),
                sqlState,
                safeMessage(root.getMessage())
        );
    }

    private static String safeMessage(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        String safe = message
                .replaceAll("(?i)(password|token|secret|authorization)(\\s*[=:]\\s*)[^\\s,;]+", "$1$2[REDACTED]")
                .replaceAll("(?i)Key \\([^)]*\\)=\\([^)]*\\)", "Key (columns)=(redacted)")
                .replaceAll("(?i)Detail:.*", "Detail: [REDACTED]");
        return safe.length() > 500 ? safe.substring(0, 500) : safe;
    }

    public record FailureDetails(
            String exceptionClass,
            String rootCauseClass,
            String sqlState,
            String message
    ) {
    }

    public static final class Trace {

        private final String requestId;
        private final String path;
        private final String libraryId;
        private final Instant requestStartedAt;
        private final List<DiagnosticStep> steps = new ArrayList<>();
        private List<String> roles = List.of();

        private Trace(String requestId, String path, String libraryId) {
            this.requestId = requestId;
            this.path = path;
            this.libraryId = libraryId;
            this.requestStartedAt = Instant.now();
            run("Browser dashboard", "Receive " + path, () -> null);
        }

        public String requestId() {
            return requestId;
        }

        public String path() {
            return path;
        }

        public String libraryId() {
            return libraryId;
        }

        public Instant requestStartedAt() {
            return requestStartedAt;
        }

        public synchronized void setRoles(List<String> roles) {
            this.roles = List.copyOf(roles);
        }

        public synchronized List<String> roles() {
            return roles;
        }

        public synchronized <T> T run(String stage, String operation, Supplier<T> action) {
            Instant start = Instant.now();
            int index = steps.size();
            steps.add(new DiagnosticStep(stage, operation, DiagnosticStatus.RUNNING, start, null, 0, null, null, null));
            try {
                T value = action.get();
                finish(index, DiagnosticStatus.SUCCESS, null);
                return value;
            } catch (RuntimeException | Error failure) {
                finish(index, DiagnosticStatus.FAILED, failure);
                throw failure;
            }
        }

        public synchronized void record(String stage, String operation, boolean succeeded, Throwable failure) {
            Instant now = Instant.now();
            DiagnosticStep step = new DiagnosticStep(
                    stage, operation, succeeded ? DiagnosticStatus.SUCCESS : DiagnosticStatus.FAILED,
                    now, now, 0, null, null, null
            );
            if (!succeeded && failure != null) {
                FailureDetails details = failureDetails(failure);
                step = new DiagnosticStep(stage, operation, DiagnosticStatus.FAILED, now, now, 0,
                        details.message(), details.exceptionClass(), details.sqlState());
            }
            steps.add(step);
        }

        public synchronized void failRunning(String stage, String operation, Throwable failure) {
            for (int index = steps.size() - 1; index >= 0; index--) {
                DiagnosticStep step = steps.get(index);
                if (step.stage().equals(stage) && step.status() == DiagnosticStatus.RUNNING) {
                    steps.set(index, failedStep(step, failure));
                    return;
                }
            }
            record(stage, operation, false, failure);
        }

        public synchronized List<DiagnosticStep> snapshot() {
            return List.copyOf(steps);
        }

        public synchronized long durationMs() {
            return Math.max(0, Duration.between(requestStartedAt, Instant.now()).toMillis());
        }

        private void finish(int index, DiagnosticStatus status, Throwable failure) {
            DiagnosticStep previous = steps.get(index);
            Instant completedAt = Instant.now();
            if (failure == null) {
                steps.set(index, new DiagnosticStep(
                        previous.stage(), previous.operation(), status, previous.startedAt(), completedAt,
                        Math.max(0, Duration.between(previous.startedAt(), completedAt).toMillis()),
                        null, null, null
                ));
            } else {
                steps.set(index, failedStep(previous, failure));
            }
        }

        private DiagnosticStep failedStep(DiagnosticStep previous, Throwable failure) {
            Instant completedAt = Instant.now();
            FailureDetails details = failureDetails(failure);
            return new DiagnosticStep(
                    previous.stage(), previous.operation(), DiagnosticStatus.FAILED,
                    previous.startedAt(), completedAt,
                    Math.max(0, Duration.between(previous.startedAt(), completedAt).toMillis()),
                    details.message(), details.exceptionClass(), details.sqlState()
            );
        }
    }
}
