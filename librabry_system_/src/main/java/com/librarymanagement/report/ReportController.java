package com.librarymanagement.report;

import com.librarymanagement.common.diagnostics.DashboardRequestTrace;
import com.librarymanagement.common.response.ApiResponse;
import com.librarymanagement.common.response.PaginatedResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

@Validated
@RestController
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/api/libraries/{libraryId}/reports/dashboard")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<DashboardSummary> libraryDashboard(@PathVariable UUID libraryId) {
        DashboardSummary summary = DashboardRequestTrace.run(
                "ReportController",
                "Handle GET /api/libraries/{libraryId}/reports/dashboard",
                () -> reportService.dashboard(libraryId)
        );
        DashboardRequestTrace.run("API response", "Create successful dashboard response envelope", () -> null);
        return ApiResponse.success(
                "Request processed successfully",
                summary,
                DashboardRequestTrace.requestId(),
                DashboardRequestTrace.visibleSnapshot()
        );
    }

    @GetMapping("/api/libraries/{libraryId}/reports/dashboard/charts")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<DashboardCharts> libraryDashboardCharts(
            @PathVariable UUID libraryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ApiResponse.success(reportService.dashboardCharts(libraryId, from, to));
    }

    @GetMapping("/api/admin/reports/dashboard")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<DashboardSummary> systemDashboard(
            @RequestParam(required = false) UUID libraryId
    ) {
        DashboardSummary summary = DashboardRequestTrace.run(
                "ReportController",
                "Handle GET /api/admin/reports/dashboard",
                () -> reportService.dashboard(libraryId)
        );
        DashboardRequestTrace.run("API response", "Create successful dashboard response envelope", () -> null);
        return ApiResponse.success(
                "Request processed successfully",
                summary,
                DashboardRequestTrace.requestId(),
                DashboardRequestTrace.visibleSnapshot()
        );
    }

    @GetMapping("/api/libraries/{libraryId}/reports/{type}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ApiResponse<PaginatedResponse<Map<String, Object>>> libraryReport(
            @PathVariable UUID libraryId,
            @PathVariable ReportType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ApiResponse.success(reportService.operationalReport(libraryId, type, from, to, page, size));
    }

    @GetMapping("/api/admin/reports/{type}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<PaginatedResponse<Map<String, Object>>> systemReport(
            @PathVariable ReportType type,
            @RequestParam(required = false) UUID libraryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ApiResponse.success(reportService.operationalReport(libraryId, type, from, to, page, size));
    }

    @GetMapping("/api/libraries/{libraryId}/reports/{type}/export")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ResponseEntity<String> exportLibraryReport(
            @PathVariable UUID libraryId,
            @PathVariable ReportType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return csvResponse(type, reportService.exportCsv(libraryId, type, from, to));
    }

    @GetMapping("/api/admin/reports/{type}/export")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<String> exportSystemReport(
            @PathVariable ReportType type,
            @RequestParam(required = false) UUID libraryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return csvResponse(type, reportService.exportCsv(libraryId, type, from, to));
    }

    private ResponseEntity<String> csvResponse(ReportType type, String csv) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + type.name().toLowerCase() + ".csv\"")
                .body(csv);
    }
}
