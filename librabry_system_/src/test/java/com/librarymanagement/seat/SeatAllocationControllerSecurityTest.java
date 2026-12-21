package com.librarymanagement.seat;

import com.librarymanagement.config.SecurityConfig;
import com.librarymanagement.security.ApiAccessDeniedHandler;
import com.librarymanagement.security.ApiAuthenticationEntryPoint;
import com.librarymanagement.security.JwtConfiguration;
import com.librarymanagement.security.JwtProperties;
import com.librarymanagement.security.JwtTokenService;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.security.LibraryUserDetailsService;
import com.librarymanagement.users.Role;
import com.librarymanagement.users.User;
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

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SeatAllocationController.class)
@Import({
        SecurityConfig.class,
        JwtConfiguration.class,
        ApiAuthenticationEntryPoint.class,
        ApiAccessDeniedHandler.class
})
@TestPropertySource(properties = {
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.jwt.issuer=library-management-test"
})
class SeatAllocationControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @MockitoBean
    private SeatAllocationService allocationService;

    @MockitoBean(name = "libraryAccess")
    private LibraryAccessService libraryAccess;

    @MockitoBean
    private LibraryUserDetailsService userDetailsService;

    @Test
    void allocationRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/libraries/{libraryId}/allocations", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"candidateId":"%s","seatId":"%s"}
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(allocationService);
    }

    @Test
    void receptionistCanAllocateButAccountantCannot() throws Exception {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID seatId = UUID.randomUUID();
        when(libraryAccess.canAccess(libraryId)).thenReturn(true);
        when(allocationService.allocate(libraryId, candidateId, seatId)).thenReturn(
                new SeatAllocationResponse(
                        UUID.randomUUID(), libraryId, candidateId, seatId, "A01", UUID.randomUUID(),
                        AllocationStatus.ACTIVE, java.time.Instant.now(), null, null
                )
        );
        String request = """
                {"candidateId":"%s","seatId":"%s"}
                """.formatted(candidateId, seatId);

        mockMvc.perform(post("/api/libraries/{libraryId}/allocations", libraryId)
                        .header("Authorization", "Bearer " + tokenWithRole("RECEPTIONIST"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/libraries/{libraryId}/allocations", libraryId)
                        .header("Authorization", "Bearer " + tokenWithRole("ACCOUNTANT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/libraries/{libraryId}/allocations", libraryId)
                        .header("Authorization", "Bearer " + tokenWithRole("CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        verify(allocationService, times(1)).allocate(libraryId, candidateId, seatId);
    }

    private String tokenWithRole(String roleName) {
        Role role = mock(Role.class);
        when(role.getId()).thenReturn(UUID.randomUUID());
        when(role.getName()).thenReturn(roleName);
        User user = User.create(null, null, "staff@example.test", "not-a-real-password-hash", "Test User", null);
        user.addRole(role);
        return new JwtTokenService(jwtEncoder, jwtProperties).issueAccessToken(user).value();
    }
}
