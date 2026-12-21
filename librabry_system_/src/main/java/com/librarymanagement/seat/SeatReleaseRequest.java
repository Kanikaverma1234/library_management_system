package com.librarymanagement.seat;

import jakarta.validation.constraints.Size;

public record SeatReleaseRequest(@Size(max = 255) String reason) {
}
