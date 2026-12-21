package com.librarymanagement.seat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record SeatRequest(
        @NotBlank @Size(max = 50) String seatNumber,
        @NotBlank @Size(max = 50) String seatType,
        SeatStatus status,
        @Size(max = 2000) String description,
        @Size(max = 20) String rowLabel,
        @Min(1) Integer blockNumber,
        @Min(1) Integer columnNumber
) {
}
