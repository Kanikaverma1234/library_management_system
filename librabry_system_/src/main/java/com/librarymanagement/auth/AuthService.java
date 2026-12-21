package com.librarymanagement.auth;

import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.security.AuthSession;
import com.librarymanagement.security.AuthSessionRepository;
import com.librarymanagement.security.JwtProperties;
import com.librarymanagement.security.JwtTokenService;
import com.librarymanagement.security.LibraryUserPrincipal;
import com.librarymanagement.users.AccountStatus;
import com.librarymanagement.users.User;
import com.librarymanagement.users.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthenticationManager authenticationManager;
    private final AuthSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final JwtTokenService jwtTokenService;
    private final JwtProperties jwtProperties;

    public AuthService(
            AuthenticationManager authenticationManager,
            AuthSessionRepository sessionRepository,
            UserRepository userRepository,
            JwtTokenService jwtTokenService,
            JwtProperties jwtProperties
    ) {
        this.authenticationManager = authenticationManager;
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.jwtTokenService = jwtTokenService;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public AuthTokenResponse login(LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.identifier(), request.password())
            );
        } catch (AuthenticationException ex) {
            throw invalidCredentials();
        }

        LibraryUserPrincipal principal = (LibraryUserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException("Invalid credentials.", ErrorCode.UNAUTHORIZED));
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw invalidCredentials();
        }

        user.recordLogin(LocalDateTime.now(ZoneOffset.UTC));
        UUID familyId = UUID.randomUUID();
        return createTokenResponse(user, familyId);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthTokenResponse refresh(String rawRefreshToken) {
        Instant now = Instant.now();
        String tokenHash = hashToken(rawRefreshToken);
        AuthSession sessionReference = sessionRepository.findByTokenHash(tokenHash)
                .orElseThrow(AuthService::invalidRefreshToken);
        UUID userId = sessionReference.getUser().getId();
        userRepository.findByIdForUpdate(userId)
                .orElseThrow(AuthService::invalidRefreshToken);
        AuthSession current = sessionRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(AuthService::invalidRefreshToken);

        if (!current.isActiveAt(now)) {
            revokeFamily(current.getFamilyId(), now);
            throw invalidRefreshToken();
        }

        User user = current.getUser();
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            revokeFamily(current.getFamilyId(), now);
            throw invalidRefreshToken();
        }

        UUID familyId = current.getFamilyId();
        current.revoke(now);
        return createTokenResponse(user, familyId);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        sessionRepository.findByTokenHashForUpdate(hashToken(rawRefreshToken))
                .ifPresent(session -> revokeFamily(session.getFamilyId(), Instant.now()));
    }

    private AuthTokenResponse createTokenResponse(User user, UUID familyId) {
        String rawRefreshToken = newRefreshToken();
        Instant refreshExpiry = Instant.now().plusSeconds(jwtProperties.getRefreshTokenValidityDays() * 86_400L);
        sessionRepository.save(new AuthSession(familyId, user, hashToken(rawRefreshToken), refreshExpiry));

        JwtTokenService.IssuedAccessToken accessToken = jwtTokenService.issueAccessToken(user);
        List<String> roles = user.getUserRoles().stream()
                .map(userRole -> userRole.getRole().getName())
                .sorted()
                .toList();

        return new AuthTokenResponse(
                accessToken.value(),
                rawRefreshToken,
                "Bearer",
                accessToken.expiresAt(),
                user.getId(),
                user.getLibraryId(),
                roles
        );
    }

    private void revokeFamily(UUID familyId, Instant now) {
        sessionRepository.findFamilyForUpdate(familyId).forEach(session -> session.revoke(now));
    }

    private static String newRefreshToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime.", ex);
        }
    }

    private static ApiException invalidCredentials() {
        return new ApiException("Invalid username or password.", ErrorCode.UNAUTHORIZED);
    }

    private static ApiException invalidRefreshToken() {
        return new ApiException("Refresh token is invalid or expired.", ErrorCode.UNAUTHORIZED);
    }
}
