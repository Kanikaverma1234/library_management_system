package com.librarymanagement.room;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RoomRequest(
        @NotNull UUID floorId,
        @NotBlank @Size(max = 120) String name,
        @Size(max = 2000) String description
) {
}
