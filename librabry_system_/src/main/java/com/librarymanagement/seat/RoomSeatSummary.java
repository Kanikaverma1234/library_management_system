package com.librarymanagement.seat;

import java.util.UUID;

public record RoomSeatSummary(
        UUID id,
        UUID floorId,
        String floorName,
        int floorNumber,
        String name,
        long totalSeats,
        long availableSeats,
        long assignedSeats,
        long occupiedSeats,
        long unavailableSeats
) {
}
