package com.librarymanagement.room;

import java.util.UUID;

public record FloorResponse(UUID id, UUID libraryId, int floorNumber, String name, String description,
                            FacilityStatus status) {
    public static FloorResponse from(LibraryFloor floor) {
        return new FloorResponse(
                floor.getId(), floor.getLibraryId(), floor.getFloorNumber(), floor.getName(),
                floor.getDescription(), floor.getStatus()
        );
    }
}
