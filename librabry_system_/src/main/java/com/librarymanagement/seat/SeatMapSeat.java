package com.librarymanagement.seat;

import java.time.Instant;
import java.util.UUID;

public record SeatMapSeat(
        UUID id,
        String seatNumber,
        String seatType,
        SeatStatus seatStatus,
        String status,
        String description,
        String rowLabel,
        Integer blockNumber,
        Integer columnNumber,
        UUID candidateId,
        String candidateName,
        String candidateCode,
        Instant allocatedAt,
        String subscriptionStatus,
        Instant subscriptionExpiresAt,
        Instant checkedInAt,
        String attendanceStatus
) {
}
