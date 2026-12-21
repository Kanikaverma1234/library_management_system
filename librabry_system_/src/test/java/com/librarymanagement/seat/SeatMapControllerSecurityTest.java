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
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SeatController.class)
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
class SeatMapControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @MockitoBean
    private SeatService seatService;

    @MockitoBean
    private SeatMapService seatMapService;

    @MockitoBean(name = "libraryAccess")
    private LibraryAccessService libraryAccess;

    @MockitoBean
    private LibraryUserDetailsService userDetailsService;

    @Test
    void mapRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/libraries/{libraryId}/seats/map", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(seatMapService);
    }

    @Test
    void receptionistCanViewLibrarySeatMap() throws Exception {
        UUID libraryId = UUID.randomUUID();
        UUID floorId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        when(libraryAccess.canAccess(libraryId)).thenReturn(true);
        when(seatMapService.get(libraryId, floorId, roomId))
                .thenReturn(new SeatMapResponse(List.of(), List.of(), roomId, List.of()));

        mockMvc.perform(get("/api/libraries/{libraryId}/seats/map", libraryId)
                        .param("floorId", floorId.toString())
                        .param("roomId", roomId.toString())
                        .header("Authorization", "Bearer " + tokenWithRole("RECEPTIONIST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.selectedRoomId").value(roomId.toString()));

        verify(seatMapService).get(libraryId, floorId, roomId);
    }

    @Test
    void accountantCannotViewSeatMapOrCandidateAllocationDetails() throws Exception {
        UUID libraryId = UUID.randomUUID();
        when(libraryAccess.canAccess(libraryId)).thenReturn(true);

        mockMvc.perform(get("/api/libraries/{libraryId}/seats/map", libraryId)
                        .header("Authorization", "Bearer " + tokenWithRole("ACCOUNTANT")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(seatMapService);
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
