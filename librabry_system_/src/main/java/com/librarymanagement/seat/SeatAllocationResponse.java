package com.librarymanagement.seat;

import java.time.Instant;
import java.util.UUID;

public record SeatAllocationResponse(
        UUID id,
        UUID libraryId,
        UUID candidateId,
        UUID seatId,
        String seatNumber,
        UUID roomId,
        AllocationStatus status,
        Instant allocatedAt,
        Instant releasedAt,
        String releaseReason
) {
    public static SeatAllocationResponse from(SeatAllocation allocation, Seat seat) {
        return new SeatAllocationResponse(
                allocation.getId(), allocation.getLibraryId(), allocation.getCandidateId(), allocation.getSeatId(),
                seat.getSeatNumber(), seat.getRoomId(),
                allocation.getStatus(), allocation.getAllocatedAt(), allocation.getReleasedAt(),
                allocation.getReleaseReason()
        );
    }
}
