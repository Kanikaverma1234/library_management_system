package com.librarymanagement.seat;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SeatReassignmentRequest(@NotNull UUID seatId) {
}
