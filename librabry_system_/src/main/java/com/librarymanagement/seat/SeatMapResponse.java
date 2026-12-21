package com.librarymanagement.seat;

import java.util.List;
import java.util.UUID;

public record SeatMapResponse(
        List<FloorSeatSummary> floors,
        List<RoomSeatSummary> rooms,
        UUID selectedRoomId,
        List<SeatMapSeat> seats
) {
}
