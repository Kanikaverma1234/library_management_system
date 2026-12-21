package com.librarymanagement.report;

import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.diagnostics.DashboardRequestTrace;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.security.LibraryAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.BadSqlGrammarException;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReportServiceTest {

    private JdbcTemplate jdbcTemplate;
    private LibraryService libraryService;
    private LibraryAccessService accessService;
    private ReportService reportService;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        libraryService = mock(LibraryService.class);
        accessService = mock(LibraryAccessService.class);
        reportService = new ReportService(
                jdbcTemplate, libraryService, accessService, "Asia/Kolkata"
        );
    }

    @Test
    void rejectsInvalidDateRangesBeforeQuerying() {
        UUID libraryId = UUID.randomUUID();
        when(accessService.hasAnyRole(any(String[].class))).thenReturn(true);
        when(accessService.canAccess(libraryId)).thenReturn(true);

        assertThrows(ApiException.class, () -> reportService.operationalReport(
                libraryId, ReportType.ATTENDANCE,
                LocalDate.of(2026, 11, 3), LocalDate.of(2026, 11, 2), 0, 20
        ));

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void rejectsSystemWideReportsForNonSuperAdmins() {
        when(accessService.hasAnyRole(any(String[].class))).thenReturn(true);
        when(accessService.isSuperAdmin()).thenReturn(false);

        assertThrows(ApiException.class, () -> reportService.operationalReport(
                null, ReportType.LIBRARY_PERFORMANCE, null, null, 0, 20
        ));

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void accountantCannotAccessOperationalDashboard() {
        UUID libraryId = UUID.randomUUID();
        when(accessService.canAccess(libraryId)).thenReturn(true);
        when(accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST")).thenReturn(false);

        assertThrows(ApiException.class, () -> reportService.dashboard(libraryId));

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void dashboardUsesTypedLibraryFiltersAndReturnsEmptyLibraryMetrics() {
        UUID libraryId = UUID.randomUUID();
        when(accessService.canAccess(libraryId)).thenReturn(true);
        when(accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST")).thenReturn(true);
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(0L);
        when(jdbcTemplate.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
                .thenReturn(BigDecimal.ZERO);

        DashboardSummary result = reportService.dashboard(libraryId);

        assertEquals(0, result.totalCandidates());
        assertEquals(0, result.activeFloors());
        assertEquals(0, result.activeRooms());
        assertEquals(0, result.totalSeats());
        assertEquals(BigDecimal.ZERO, result.todayCollections());
        verify(jdbcTemplate, times(18)).queryForObject(anyString(), eq(Long.class), any(Object[].class));
        verify(jdbcTemplate, times(4)).queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class));
        verify(libraryService).requireLibrary(libraryId);

        ArgumentCaptor<String> scopedQueries = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> scopedArguments = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate, times(18)).queryForObject(
                scopedQueries.capture(), eq(Long.class), scopedArguments.capture());
        verify(jdbcTemplate, times(4)).queryForObject(
                scopedQueries.capture(), eq(BigDecimal.class), scopedArguments.capture());
        assertTrue(scopedQueries.getAllValues().stream()
                .allMatch(query -> query.contains("library_id = ?") && !query.contains("cast(")));
        assertTrue(scopedArguments.getAllValues().stream()
                .allMatch(arguments -> Arrays.asList(arguments).contains(libraryId)));
        assertTrue(scopedArguments.getAllValues().stream()
                .flatMap(Arrays::stream)
                .noneMatch(Instant.class::isInstance));
        assertTrue(scopedArguments.getAllValues().stream()
                .flatMap(Arrays::stream)
                .anyMatch(OffsetDateTime.class::isInstance));
        assertTrue(scopedQueries.getAllValues().stream().anyMatch(query -> query.contains("from library_floors")));
        assertTrue(scopedQueries.getAllValues().stream().anyMatch(query -> query.contains("from rooms")));
        assertTrue(scopedQueries.getAllValues().stream().anyMatch(query -> query.contains("checked_out_at")));
        assertTrue(scopedQueries.getAllValues().stream().anyMatch(query -> query.contains("remaining_balance > 0")));
        assertTrue(scopedQueries.getAllValues().stream().anyMatch(query ->
                query.contains("from seat_allocations allocation")
                        && query.contains("attendance.status = 'CHECKED_IN'")));
        assertTrue(scopedQueries.getAllValues().stream().anyMatch(query ->
                query.contains("from seats s") && query.contains("not exists")
                        && query.contains("allocation.status = 'ACTIVE'")));
        List<String> collectionQueries = scopedQueries.getAllValues().stream()
                .filter(query -> query.contains("from payments p"))
                .toList();
        assertEquals(2, collectionQueries.size());
        assertTrue(collectionQueries.stream()
                .allMatch(query -> query.split("(?i)\\bwhere\\b", -1).length - 1 == 1));
        assertTrue(collectionQueries.stream()
                .allMatch(query -> query.contains("p.received_at") && query.contains("and p.library_id = ?")));
    }

    @Test
    void dashboardReturnsDatabaseMetricsForExistingLibraryRecords() {
        UUID libraryId = UUID.randomUUID();
        when(accessService.canAccess(libraryId)).thenReturn(true);
        when(accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST")).thenReturn(true);
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(9L, 7L, 2L, 6L, 2L, 1L, 4L, 3L, 7L, 2L, 4L, 6L, 100L,
                        31L, 69L, 5L, 3L, 2L);
        when(jdbcTemplate.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
                .thenReturn(new BigDecimal("125.50"), new BigDecimal("2400.00"),
                        new BigDecimal("300.00"), new BigDecimal("25.00"));

        DashboardSummary result = reportService.dashboard(libraryId);

        assertEquals(9, result.totalCandidates());
        assertEquals(7, result.activeCandidates());
        assertEquals(2, result.currentlyCheckedInCandidates());
        assertEquals(6, result.totalStaff());
        assertEquals(2, result.totalFloors());
        assertEquals(1, result.activeFloors());
        assertEquals(4, result.totalRooms());
        assertEquals(3, result.activeRooms());
        assertEquals(7, result.activeAllocations());
        assertEquals(2, result.todayAttendance());
        assertEquals(100, result.totalSeats());
        assertEquals(31, result.occupiedSeats());
        assertEquals(69, result.availableSeats());
        assertEquals(5, result.activeSubscriptions());
        assertEquals(3, result.expiredSubscriptions());
        assertEquals(2, result.trialCandidates());
        assertEquals(new BigDecimal("125.50"), result.todayCollections());
        assertEquals(new BigDecimal("2400.00"), result.monthCollections());
        assertEquals(new BigDecimal("300.00"), result.outstandingPayments());
        assertEquals(new BigDecimal("25.00"), result.totalRefunds());
        assertEquals(2, result.todayCheckIns());
        assertEquals(4, result.todayCheckOuts());
        assertEquals(6, result.pendingPayments());

        ArgumentCaptor<Object[]> arguments = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate, times(18)).queryForObject(anyString(), eq(Long.class), arguments.capture());
        verify(jdbcTemplate, times(4)).queryForObject(anyString(), eq(BigDecimal.class), arguments.capture());
        assertTrue(arguments.getAllValues().stream()
                .allMatch(values -> Arrays.asList(values).contains(libraryId)));
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void dashboardChartsUseScopedDateRangeAndReturnEmptySeriesForQuietLibrary() {
        UUID libraryId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 10, 1);
        LocalDate to = LocalDate.of(2026, 10, 31);
        when(accessService.canAccess(libraryId)).thenReturn(true);
        when(accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST")).thenReturn(true);
        doAnswer(invocation -> List.of()).when(jdbcTemplate)
                .query(anyString(), any(RowMapper.class), any(Object[].class));

        DashboardCharts result = reportService.dashboardCharts(libraryId, from, to);

        assertEquals(from, result.from());
        assertEquals(to, result.to());
        assertTrue(result.candidateRegistrations().isEmpty());
        assertTrue(result.monthlyRevenue().isEmpty());
        assertTrue(result.attendance().isEmpty());
        assertTrue(result.subscriptionStatuses().isEmpty());
        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> arguments = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate, times(4)).query(queries.capture(), any(RowMapper.class), arguments.capture());
        assertTrue(queries.getAllValues().stream().allMatch(query -> query.contains("library_id = ?")));
        assertTrue(queries.getAllValues().stream().anyMatch(query ->
                query.contains("greatest(months.month") && query.contains("least(months.month")));
        assertTrue(arguments.getAllValues().stream().allMatch(values -> Arrays.asList(values).contains(libraryId)));
    }

    @Test
    void dashboardChartsRejectInvalidDateRangeBeforeQuerying() {
        UUID libraryId = UUID.randomUUID();
        when(accessService.canAccess(libraryId)).thenReturn(true);
        when(accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST")).thenReturn(true);

        assertThrows(ApiException.class, () -> reportService.dashboardCharts(
                libraryId, LocalDate.of(2026, 10, 31), LocalDate.of(2026, 10, 1)));

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void dashboardTreatsNullCountAndAggregateResultsAsZero() {
        UUID libraryId = UUID.randomUUID();
        when(accessService.canAccess(libraryId)).thenReturn(true);
        when(accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST")).thenReturn(true);
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenAnswer(invocation -> null);
        when(jdbcTemplate.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
                .thenAnswer(invocation -> null);

        DashboardSummary result = reportService.dashboard(libraryId);

        assertEquals(0, result.totalCandidates());
        assertEquals(0, result.activeFloors());
        assertEquals(0, result.activeRooms());
        assertEquals(0, result.totalSeats());
        assertEquals(BigDecimal.ZERO, result.todayCollections());
        assertEquals(BigDecimal.ZERO, result.monthCollections());
        assertEquals(BigDecimal.ZERO, result.outstandingPayments());
        assertEquals(BigDecimal.ZERO, result.totalRefunds());
    }

    @Test
    void dashboardTraceRecordsTheFailingMetricAndSqlStateWithoutSwallowingIt() {
        UUID libraryId = UUID.randomUUID();
        when(accessService.canAccess(libraryId)).thenReturn(true);
        when(accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST")).thenReturn(true);
        when(jdbcTemplate.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
                .thenThrow(new BadSqlGrammarException(
                        "dashboard metric",
                        "select coalesce(sum(p.amount - p.refunded_amount), 0) from payments p where p.received_at >= ?",
                        new SQLException("relation payments does not exist", "42P01")
                ));
        DashboardRequestTrace.Trace trace = DashboardRequestTrace.begin(
                "/api/libraries/" + libraryId + "/reports/dashboard"
        );

        try {
            assertThrows(BadSqlGrammarException.class, () -> reportService.dashboard(libraryId));

            var failedQuery = trace.snapshot().stream()
                    .filter(step -> step.stage().equals("PostgreSQL query"))
                    .findFirst()
                    .orElseThrow();
            assertEquals("FAILED", failedQuery.status().name());
            assertEquals("42P01", failedQuery.sqlState());
            assertTrue(failedQuery.operation().contains("Collections received today"));
            assertTrue(failedQuery.operation().contains("?"));
        } finally {
            DashboardRequestTrace.clear();
        }
    }

    @Test
    void dashboardRejectsLibrariesOutsideTheCurrentUsersScope() {
        UUID libraryId = UUID.randomUUID();
        when(accessService.canAccess(libraryId)).thenReturn(false);

        assertThrows(ApiException.class, () -> reportService.dashboard(libraryId));

        verifyNoInteractions(jdbcTemplate);
        verify(libraryService, never()).requireLibrary(any());
    }

    @Test
    void systemDashboardAllowsOnlyUnscopedSuperAdminMetrics() {
        when(accessService.isSuperAdmin()).thenReturn(true);
        when(accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST")).thenReturn(true);
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class))).thenReturn(0L);
        when(jdbcTemplate.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
                .thenReturn(BigDecimal.ZERO);

        DashboardSummary result = reportService.dashboard(null);

        assertEquals(0, result.activeFloors());
        assertEquals(0, result.activeRooms());
        verify(jdbcTemplate, times(18)).queryForObject(anyString(), eq(Long.class), any(Object[].class));
        verify(jdbcTemplate, times(4)).queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class));
        verify(libraryService, never()).requireLibrary(any());

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate, times(18)).queryForObject(queries.capture(), eq(Long.class), any(Object[].class));
        assertTrue(queries.getAllValues().stream().noneMatch(query -> query.contains("library_id = ?")));
        assertTrue(queries.getAllValues().stream().anyMatch(query -> query.contains("from library_floors")));
        assertTrue(queries.getAllValues().stream().anyMatch(query -> query.contains("from rooms")));
    }
}
