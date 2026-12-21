package com.librarymanagement.auth;

import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.security.AuthSession;
import com.librarymanagement.security.AuthSessionRepository;
import com.librarymanagement.security.JwtProperties;
import com.librarymanagement.security.JwtTokenService;
import com.librarymanagement.users.User;
import com.librarymanagement.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    private AuthenticationManager authenticationManager;
    private AuthSessionRepository sessionRepository;
    private UserRepository userRepository;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authenticationManager = mock(AuthenticationManager.class);
        sessionRepository = mock(AuthSessionRepository.class);
        userRepository = mock(UserRepository.class);
        JwtProperties properties = new JwtProperties();
        properties.setIssuer("test-issuer");
        properties.setSecret("dGVzdA==");
        authService = new AuthService(
                authenticationManager,
                sessionRepository,
                userRepository,
                mock(JwtTokenService.class),
                properties
        );
    }

    @Test
    void loginReturnsGenericUnauthorizedForBadCredentials() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("details must not be exposed"));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authService.login(new LoginRequest("person@example.test", "wrong-password"))
        );

        assertEquals(ErrorCode.UNAUTHORIZED, exception.getErrorCode());
        assertEquals("Invalid username or password.", exception.getMessage());
    }

    @Test
    void refreshingARevokedTokenRevokesItsTokenFamily() {
        AuthSession currentSession = mock(AuthSession.class);
        User user = mock(User.class);
        UUID userId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(sessionRepository.findByTokenHash(anyString())).thenReturn(Optional.of(currentSession));
        when(sessionRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(currentSession));
        when(currentSession.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(currentSession.isActiveAt(any())).thenReturn(false);
        when(currentSession.getFamilyId()).thenReturn(familyId);
        when(sessionRepository.findFamilyForUpdate(familyId)).thenReturn(List.of(currentSession));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authService.refresh("revoked-refresh-token")
        );

        assertEquals(ErrorCode.UNAUTHORIZED, exception.getErrorCode());
        verify(currentSession).revoke(any());
        verify(userRepository).findByIdForUpdate(userId);
    }

    @Test
    void logoutRevokesEveryTokenInTheSessionFamily() {
        AuthSession currentSession = mock(AuthSession.class);
        AuthSession siblingSession = mock(AuthSession.class);
        UUID familyId = UUID.randomUUID();
        when(sessionRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(currentSession));
        when(currentSession.getFamilyId()).thenReturn(familyId);
        when(sessionRepository.findFamilyForUpdate(familyId))
                .thenReturn(List.of(currentSession, siblingSession));

        authService.logout("valid-refresh-token");

        verify(currentSession).revoke(any());
        verify(siblingSession).revoke(any());
    }
}
