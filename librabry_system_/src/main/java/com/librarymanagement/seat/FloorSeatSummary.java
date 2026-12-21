package com.librarymanagement.seat;

import java.util.UUID;

public record FloorSeatSummary(
        UUID id,
        int floorNumber,
        String name,
        long totalRooms,
        long totalSeats,
        long availableSeats,
        long assignedSeats,
        long occupiedSeats,
        long unavailableSeats
) {
}
