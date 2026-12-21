package com.librarymanagement.library;

import com.librarymanagement.config.SecurityConfig;
import com.librarymanagement.security.ApiAccessDeniedHandler;
import com.librarymanagement.security.ApiAuthenticationEntryPoint;
import com.librarymanagement.security.JwtConfiguration;
import com.librarymanagement.security.JwtProperties;
import com.librarymanagement.security.JwtTokenService;
import com.librarymanagement.security.LibraryUserDetailsService;
import com.librarymanagement.users.Role;
import com.librarymanagement.users.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LibraryController.class)
@Import({SecurityConfig.class, JwtConfiguration.class, ApiAuthenticationEntryPoint.class, ApiAccessDeniedHandler.class})
@TestPropertySource(properties = {
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.jwt.issuer=library-management-test"
})
class LibraryCreationSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @MockitoBean
    private LibraryService libraryService;

    @MockitoBean
    private LibraryUserDetailsService userDetailsService;

    @BeforeEach
    void setUp() {
        when(libraryService.create(any())).thenReturn(new LibraryResponse(
                UUID.randomUUID(),
                "SUPREME",
                "Supreme Library",
                "Library Road",
                "+91 9876543210",
                "library@example.test",
                null,
                null,
                LibraryStatus.ACTIVE,
                "Asia/Kolkata"
        ));
    }

    @Test
    void libraryCreationRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/libraries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libraryRequest()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(libraryService);
    }

    @Test
    void jwtIssuedForSuperAdminCanCreateFirstLibrary() throws Exception {
        mockMvc.perform(post("/api/libraries")
                        .header("Authorization", "Bearer " + tokenWithRole("SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libraryRequest()))
                .andExpect(status().isOk());

        verify(libraryService).create(any(LibraryRequest.class));
    }

    @Test
    void validJwtWithoutSuperAdminRoleCannotCreateLibrary() throws Exception {
        mockMvc.perform(post("/api/libraries")
                        .header("Authorization", "Bearer " + tokenWithRole("RECEPTIONIST"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libraryRequest()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(libraryService);
    }

    private String tokenWithRole(String roleName) {
        Role role = mock(Role.class);
        when(role.getId()).thenReturn(UUID.randomUUID());
        when(role.getName()).thenReturn(roleName);

        User user = User.create(null, null, "admin@example.test", "not-a-real-password-hash", "Test Admin", null);
        user.addRole(role);
        return new JwtTokenService(jwtEncoder, jwtProperties).issueAccessToken(user).value();
    }

    private String libraryRequest() {
        return """
                {
                  "libraryCode": "SUPREME",
                  "name": "Supreme Library",
                  "address": "Library Road",
                  "contactNumber": "+91 9876543210",
                  "email": "library@example.test",
                  "timezone": "Asia/Kolkata"
                }
                """;
    }
}
