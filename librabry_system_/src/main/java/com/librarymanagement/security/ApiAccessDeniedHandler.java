package com.librarymanagement.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.librarymanagement.common.diagnostics.DashboardRequestTrace;
import com.librarymanagement.common.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

@Component
public class ApiAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger logger = LoggerFactory.getLogger(ApiAccessDeniedHandler.class);
    private final ObjectMapper objectMapper;

    public ApiAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException
    ) throws IOException {
        logger.warn("Forbidden request requestId={} path={} failureType={}",
                DashboardRequestTrace.requestId(), request.getRequestURI(),
                accessDeniedException.getClass().getSimpleName());
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String requestId = DashboardRequestTrace.requestId();
        if (requestId != null) {
            response.setHeader("X-Request-ID", requestId);
        }
        DashboardRequestTrace.record(
                "Authorization",
                "Reject dashboard request due to role or library scope",
                false,
                accessDeniedException
        );
        objectMapper.writeValue(
                response.getOutputStream(),
                ApiResponse.error(
                        "You are not permitted to access this resource.",
                        "FORBIDDEN",
                        requestId,
                        DashboardRequestTrace.visibleSnapshot()
                )
        );
    }
}
