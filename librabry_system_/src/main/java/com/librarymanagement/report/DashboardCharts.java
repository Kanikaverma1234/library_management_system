package com.librarymanagement.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DashboardCharts(
        LocalDate from,
        LocalDate to,
        List<RegistrationPoint> candidateRegistrations,
        List<RevenuePoint> monthlyRevenue,
        List<AttendancePoint> attendance,
        List<StatusCount> subscriptionStatuses
) {
    public record RegistrationPoint(LocalDate date, long registrations) {
    }

    public record RevenuePoint(LocalDate month, BigDecimal revenue) {
    }

    public record AttendancePoint(LocalDate date, long checkIns, long checkOuts) {
    }

    public record StatusCount(String status, long count) {
    }
}
