package com.librarymanagement.common.diagnostics;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Profile("dev")
@ConditionalOnProperty(name = "app.diagnostics.dashboard-enabled", havingValue = "true")
public class DashboardDiagnosticsFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(DashboardDiagnosticsFilter.class);
    private static final Pattern DASHBOARD_PATH = Pattern.compile(
            "^/api/(libraries/[0-9a-fA-F-]{36}/reports/dashboard|admin/reports/dashboard)$"
    );

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !DASHBOARD_PATH.matcher(request.getRequestURI()).matches();
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        DashboardRequestTrace.Trace trace = DashboardRequestTrace.begin(
                request.getRequestURI(), request.getHeader("X-Request-ID"));
        response.setHeader("X-Request-ID", trace.requestId());
        MDC.put("requestId", trace.requestId());
        long startedAt = System.nanoTime();
        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = Math.max(0, (System.nanoTime() - startedAt) / 1_000_000);
            logger.info(
                    "Dashboard request completed requestId={} path={} libraryId={} roles={} status={} durationMs={}",
                    trace.requestId(), trace.path(), trace.libraryId(), trace.roles(),
                    response.getStatus(), durationMs
            );
            MDC.remove("requestId");
            DashboardRequestTrace.clear();
        }
    }
}
