package com.librarymanagement.auth;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AuthTokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        Instant accessTokenExpiresAt,
        UUID userId,
        UUID libraryId,
        List<String> roles
) {
}
