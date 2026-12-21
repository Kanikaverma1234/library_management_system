package com.librarymanagement.report;

import java.math.BigDecimal;

public record DashboardSummary(
        long totalCandidates,
        long activeCandidates,
        long currentlyCheckedInCandidates,
        long totalStaff,
        long totalFloors,
        long activeFloors,
        long totalRooms,
        long activeRooms,
        long activeAllocations,
        long todayAttendance,
        long totalSeats,
        long occupiedSeats,
        long availableSeats,
        long activeSubscriptions,
        long expiredSubscriptions,
        long trialCandidates,
        BigDecimal todayCollections,
        BigDecimal monthCollections,
        BigDecimal outstandingPayments,
        BigDecimal totalRefunds,
        long todayCheckIns,
        long todayCheckOuts,
        long pendingPayments
) {
}
