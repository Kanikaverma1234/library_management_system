package com.librarymanagement.seat;

import java.util.UUID;

public record SeatResponse(
        UUID id,
        UUID libraryId,
        UUID roomId,
        String seatNumber,
        String seatType,
        SeatStatus status,
        String description,
        String rowLabel,
        Integer blockNumber,
        Integer columnNumber
) {
    public static SeatResponse from(Seat seat) {
        return new SeatResponse(
                seat.getId(), seat.getLibraryId(), seat.getRoomId(), seat.getSeatNumber(),
                seat.getSeatType(), seat.getStatus(), seat.getDescription(),
                seat.getRowLabel(), seat.getBlockNumber(), seat.getColumnNumber()
        );
    }
}
