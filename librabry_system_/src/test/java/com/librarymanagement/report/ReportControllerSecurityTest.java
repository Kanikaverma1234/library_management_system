package com.librarymanagement.report;

import com.librarymanagement.config.SecurityConfig;
import com.librarymanagement.common.diagnostics.DashboardDiagnosticsFilter;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReportController.class)
@Import({SecurityConfig.class, JwtConfiguration.class, ApiAuthenticationEntryPoint.class, ApiAccessDeniedHandler.class,
        DashboardDiagnosticsFilter.class})
@TestPropertySource(properties = {
        "spring.profiles.active=dev",
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.jwt.issuer=library-management-test",
        "app.diagnostics.dashboard-enabled=true"
})
class ReportControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @MockitoBean
    private ReportService reportService;

    @MockitoBean(name = "libraryAccess")
    private LibraryAccessService libraryAccessService;

    @MockitoBean
    private LibraryUserDetailsService userDetailsService;

    @Test
    void dashboardRequiresAuthentication() throws Exception {
        UUID libraryId = UUID.randomUUID();

        mockMvc.perform(get("/api/libraries/{libraryId}/reports/dashboard", libraryId))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> org.junit.jupiter.api.Assertions.assertNotNull(
                        result.getResponse().getHeader("X-Request-ID")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.requestId").isNotEmpty());

        verifyNoInteractions(reportService);
    }

    @Test
    void superAdminCanAccessLibraryDashboard() throws Exception {
        UUID libraryId = UUID.randomUUID();
        String requestId = "e86c16dd-395b-4c62-a6c1-3a260ed38886";
        when(libraryAccessService.canAccess(libraryId)).thenReturn(true);
        when(reportService.dashboard(libraryId)).thenReturn(emptySummary());

        mockMvc.perform(get("/api/libraries/{libraryId}/reports/dashboard", libraryId)
                        .header("X-Request-ID", requestId)
                        .header("Authorization", "Bearer " + tokenWithRole("SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.requestId").value(requestId))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("X-Request-ID", requestId))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.diagnostics.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        verify(reportService).dashboard(libraryId);
    }

    @Test
    void authenticatedUserWithoutAllowedRoleCannotAccessDashboard() throws Exception {
        UUID libraryId = UUID.randomUUID();
        when(libraryAccessService.canAccess(libraryId)).thenReturn(true);

        mockMvc.perform(get("/api/libraries/{libraryId}/reports/dashboard", libraryId)
                        .header("Authorization", "Bearer " + tokenWithRole("ACCOUNTANT")))
                .andExpect(status().isForbidden())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.diagnostics.length()").value(0));

        verifyNoInteractions(reportService);
    }

    @Test
    void libraryAdminCanAccessDashboardChartsForDateRange() throws Exception {
        UUID libraryId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 10, 1);
        LocalDate to = LocalDate.of(2026, 10, 31);
        when(libraryAccessService.canAccess(libraryId)).thenReturn(true);
        when(reportService.dashboardCharts(libraryId, from, to)).thenReturn(
                new DashboardCharts(from, to, java.util.List.of(), java.util.List.of(),
                        java.util.List.of(), java.util.List.of())
        );

        mockMvc.perform(get("/api/libraries/{libraryId}/reports/dashboard/charts", libraryId)
                        .param("from", from.toString())
                        .param("to", to.toString())
                        .header("Authorization", "Bearer " + tokenWithRole("LIBRARY_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.from").value(from.toString()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.to").value(to.toString()));

        verify(reportService).dashboardCharts(libraryId, from, to);
    }

    private String tokenWithRole(String roleName) {
        Role role = mock(Role.class);
        when(role.getId()).thenReturn(UUID.randomUUID());
        when(role.getName()).thenReturn(roleName);

        User user = User.create(null, null, "admin@example.test", "not-a-real-password-hash", "Test Admin", null);
        user.addRole(role);
        return new JwtTokenService(jwtEncoder, jwtProperties).issueAccessToken(user).value();
    }

    private DashboardSummary emptySummary() {
        return new DashboardSummary(
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                0, 0, 0
        );
    }
}
