package com.librarymanagement.room;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "rooms")
public class Room {

    @Id
    private UUID id;

    @Column(name = "library_id", nullable = false)
    private UUID libraryId;

    @Column(name = "floor_id")
    private UUID floorId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private FacilityStatus status;

    protected Room() {
    }

    public static Room create(UUID libraryId, UUID floorId, String name, String description) {
        Room room = new Room();
        room.id = UUID.randomUUID();
        room.libraryId = libraryId;
        room.floorId = floorId;
        room.name = name;
        room.description = description;
        room.status = FacilityStatus.ACTIVE;
        return room;
    }

    public void update(UUID floorId, String name, String description) {
        this.floorId = floorId;
        this.name = name;
        this.description = description;
    }

    public void deactivate() {
        status = FacilityStatus.INACTIVE;
    }

    public UUID getId() { return id; }
    public UUID getLibraryId() { return libraryId; }
    public UUID getFloorId() { return floorId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public FacilityStatus getStatus() { return status; }
}
