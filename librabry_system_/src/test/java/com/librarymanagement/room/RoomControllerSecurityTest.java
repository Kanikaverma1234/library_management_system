package com.librarymanagement.room;

import com.librarymanagement.config.SecurityConfig;
import com.librarymanagement.common.response.PaginatedResponse;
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

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RoomController.class)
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
class RoomControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @MockitoBean
    private RoomService roomService;

    @MockitoBean(name = "libraryAccess")
    private LibraryAccessService libraryAccess;

    @MockitoBean
    private LibraryUserDetailsService userDetailsService;

    @Test
    void roomListingRequiresAuthentication() throws Exception {
        UUID libraryId = UUID.randomUUID();

        mockMvc.perform(get("/api/libraries/{libraryId}/rooms", libraryId))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(roomService);
    }

    @Test
    void superAdminCanListRoomsForSelectedFloor() throws Exception {
        UUID libraryId = UUID.randomUUID();
        UUID floorId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        when(libraryAccess.canAccess(libraryId)).thenReturn(true);
        when(roomService.searchRooms(
                eq(libraryId), eq(floorId), isNull(), isNull(), any()
        )).thenReturn(new PaginatedResponse<>(
                List.of(new RoomResponse(roomId, libraryId, floorId, "Reading Hall", null, FacilityStatus.ACTIVE)),
                0, 20, 1, 1
        ));

        mockMvc.perform(get("/api/libraries/{libraryId}/rooms", libraryId)
                        .param("floorId", floorId.toString())
                        .header("Authorization", "Bearer " + tokenWithRole("SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].floorId").value(floorId.toString()));

        verify(roomService).searchRooms(eq(libraryId), eq(floorId), isNull(), isNull(), any());
    }

    @Test
    void receptionistCanReadFloorsAndRoomsForSeatNavigation() throws Exception {
        UUID libraryId = UUID.randomUUID();
        UUID floorId = UUID.randomUUID();
        when(libraryAccess.canAccess(libraryId)).thenReturn(true);
        when(roomService.floors(libraryId)).thenReturn(List.of(
                new FloorResponse(floorId, libraryId, 1, "First Floor", null, FacilityStatus.ACTIVE)
        ));
        when(roomService.searchRooms(eq(libraryId), isNull(), isNull(), isNull(), any()))
                .thenReturn(new PaginatedResponse<>(List.of(), 0, 20, 0, 0));
        String token = tokenWithRole("RECEPTIONIST");

        mockMvc.perform(get("/api/libraries/{libraryId}/floors", libraryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(floorId.toString()));
        mockMvc.perform(get("/api/libraries/{libraryId}/rooms", libraryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isArray());

        verify(roomService).floors(libraryId);
        verify(roomService).searchRooms(eq(libraryId), isNull(), isNull(), isNull(), any());
    }

    @Test
    void cannotListRoomsOutsideAuthorizedLibrary() throws Exception {
        UUID libraryId = UUID.randomUUID();
        when(libraryAccess.canAccess(libraryId)).thenReturn(false);

        mockMvc.perform(get("/api/libraries/{libraryId}/rooms", libraryId)
                        .header("Authorization", "Bearer " + tokenWithRole("LIBRARY_ADMIN")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(roomService);
    }

    @Test
    void createsRoomWithTheSelectedFloor() throws Exception {
        UUID libraryId = UUID.randomUUID();
        UUID floorId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        when(libraryAccess.canAccess(libraryId)).thenReturn(true);
        when(roomService.createRoom(eq(libraryId), any(RoomRequest.class))).thenReturn(
                new RoomResponse(roomId, libraryId, floorId, "Reading Hall", null, FacilityStatus.ACTIVE)
        );

        mockMvc.perform(post("/api/libraries/{libraryId}/rooms", libraryId)
                        .header("Authorization", "Bearer " + tokenWithRole("SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "floorId": "%s",
                                  "name": "Reading Hall",
                                  "description": "Quiet study area"
                                }
                                """.formatted(floorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.floorId").value(floorId.toString()));

        verify(roomService).createRoom(eq(libraryId), argThat(request ->
                floorId.equals(request.floorId()) && "Reading Hall".equals(request.name())
        ));
    }

    @Test
    void rejectsRoomWithoutFloorBeforeCallingService() throws Exception {
        UUID libraryId = UUID.randomUUID();
        when(libraryAccess.canAccess(libraryId)).thenReturn(true);

        mockMvc.perform(post("/api/libraries/{libraryId}/rooms", libraryId)
                        .header("Authorization", "Bearer " + tokenWithRole("SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Reading Hall"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(roomService);
    }

    private String tokenWithRole(String roleName) {
        Role role = mock(Role.class);
        when(role.getId()).thenReturn(UUID.randomUUID());
        when(role.getName()).thenReturn(roleName);

        User user = User.create(null, null, "admin@example.test", "not-a-real-password-hash", "Test Admin", null);
        user.addRole(role);
        return new JwtTokenService(jwtEncoder, jwtProperties).issueAccessToken(user).value();
    }
}
