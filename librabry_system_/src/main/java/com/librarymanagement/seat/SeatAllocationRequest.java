package com.librarymanagement.seat;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SeatAllocationRequest(@NotNull UUID candidateId, @NotNull UUID seatId) {
}
