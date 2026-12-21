package com.librarymanagement.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LibraryAccessServiceTest {

    private final LibraryAccessService libraryAccessService = new LibraryAccessService();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void libraryAdminCanOnlyAccessTheirOwnLibrary() {
        UUID ownLibrary = UUID.randomUUID();
        authenticate(ownLibrary, "ROLE_LIBRARY_ADMIN");

        assertTrue(libraryAccessService.canAccess(ownLibrary));
        assertFalse(libraryAccessService.canAccess(UUID.randomUUID()));
    }

    @Test
    void superAdminCanAccessAnyLibrary() {
        authenticate(null, "ROLE_SUPER_ADMIN");

        assertTrue(libraryAccessService.canAccess(UUID.randomUUID()));
    }

    private void authenticate(UUID libraryId, String role) {
        Map<String, Object> claims = libraryId == null
                ? Map.of("sub", UUID.randomUUID().toString())
                : Map.of("sub", UUID.randomUUID().toString(), "library_id", libraryId.toString());
        Instant now = Instant.now();
        Jwt jwt = new Jwt("test-token", now, now.plusSeconds(60), Map.of("alg", "HS256"), claims);
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(
                jwt,
                List.of(new SimpleGrantedAuthority(role))
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
