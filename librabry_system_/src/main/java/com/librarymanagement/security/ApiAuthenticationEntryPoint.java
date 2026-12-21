package com.librarymanagement.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.librarymanagement.common.diagnostics.DashboardRequestTrace;
import com.librarymanagement.common.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

@Component
public class ApiAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger logger = LoggerFactory.getLogger(ApiAuthenticationEntryPoint.class);
    private final ObjectMapper objectMapper;

    public ApiAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {
        String authorization = request.getHeader("Authorization");
        boolean bearerProvided = authorization != null
                && authorization.regionMatches(true, 0, "Bearer ", 0, "Bearer ".length());
        logger.warn("Unauthenticated request requestId={} path={} (bearerProvided={}, failureType={})",
                DashboardRequestTrace.requestId(), request.getRequestURI(),
                bearerProvided, authException.getClass().getSimpleName());
        DashboardRequestTrace.record(
                "Authentication / JWT validation",
                "Reject unauthenticated dashboard request",
                false,
                authException
        );
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String requestId = DashboardRequestTrace.requestId();
        if (requestId != null) {
            response.setHeader("X-Request-ID", requestId);
        }
        response.setHeader("WWW-Authenticate", bearerProvided
                ? "Bearer error=\"invalid_token\""
                : "Bearer");
        objectMapper.writeValue(
                response.getOutputStream(),
                ApiResponse.error(
                        bearerProvided
                                ? "The bearer access token was rejected. Check that you sent the accessToken, that it has not expired, and that the backend uses the same JWT configuration as login."
                                : "Authentication is required. Send the access token as Authorization: Bearer <accessToken>.",
                        "UNAUTHORIZED",
                        requestId,
                        DashboardRequestTrace.visibleSnapshot()
                )
        );
    }
}
