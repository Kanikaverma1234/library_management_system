package com.librarymanagement.seat;

import com.librarymanagement.config.SecurityConfig;
import com.librarymanagement.security.ApiAccessDeniedHandler;
import com.librarymanagement.security.ApiAuthenticationEntryPoint;
import com.librarymanagement.security.JwtConfiguration;
import com.librarymanagement.security.JwtProperties;
import com.librarymanagement.security.JwtTokenService;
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

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CandidateSeatController.class)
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
class CandidateSeatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @MockitoBean
    private SeatAllocationService allocationService;

    @MockitoBean
    private LibraryUserDetailsService userDetailsService;

    @Test
    void candidateCanReadTheirCurrentSeat() throws Exception {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID seatId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        when(allocationService.currentForAuthenticatedCandidate()).thenReturn(new SeatAllocationResponse(
                UUID.randomUUID(), libraryId, candidateId, seatId, "A-1", roomId,
                AllocationStatus.ACTIVE, Instant.now(), null, null
        ));

        mockMvc.perform(get("/api/candidates/me/seat")
                        .header("Authorization", "Bearer " + tokenWithRole("CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.candidateId").value(candidateId.toString()))
                .andExpect(jsonPath("$.data.seatNumber").value("A-1"));

        verify(allocationService).currentForAuthenticatedCandidate();
    }

    @Test
    void staffCannotReadCandidateSeatEndpoint() throws Exception {
        mockMvc.perform(get("/api/candidates/me/seat")
                        .header("Authorization", "Bearer " + tokenWithRole("SUPER_ADMIN")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(allocationService);
    }

    @Test
    void seatEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/candidates/me/seat")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(allocationService);
    }

    private String tokenWithRole(String roleName) {
        Role role = mock(Role.class);
        when(role.getId()).thenReturn(UUID.randomUUID());
        when(role.getName()).thenReturn(roleName);

        User user = User.create(null, null, "candidate@example.test", "not-a-real-password-hash", "Test User", null);
        user.addRole(role);
        return new JwtTokenService(jwtEncoder, jwtProperties).issueAccessToken(user).value();
    }
}
