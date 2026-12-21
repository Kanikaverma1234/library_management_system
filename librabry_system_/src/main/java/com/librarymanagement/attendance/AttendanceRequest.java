package com.librarymanagement.attendance;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AttendanceRequest(@NotNull UUID candidateId) {
}
