package com.librarymanagement.room;

import java.util.UUID;

public record RoomResponse(UUID id, UUID libraryId, UUID floorId, String name, String description,
                           FacilityStatus status) {
    public static RoomResponse from(Room room) {
        return new RoomResponse(
                room.getId(), room.getLibraryId(), room.getFloorId(), room.getName(),
                room.getDescription(), room.getStatus()
        );
    }
}
