package com.librarymanagement.room;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;

public record FloorRequest(
        @Min(-20) int floorNumber,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 2000) String description
) {
}
