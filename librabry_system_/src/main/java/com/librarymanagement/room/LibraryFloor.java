package com.librarymanagement.room;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "library_floors")
public class LibraryFloor {

    @Id
    private UUID id;

    @Column(name = "library_id", nullable = false)
    private UUID libraryId;

    @Column(name = "floor_number", nullable = false)
    private int floorNumber;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private FacilityStatus status;

    protected LibraryFloor() {
    }

    public static LibraryFloor create(UUID libraryId, int floorNumber, String name, String description) {
        LibraryFloor floor = new LibraryFloor();
        floor.id = UUID.randomUUID();
        floor.libraryId = libraryId;
        floor.floorNumber = floorNumber;
        floor.name = name;
        floor.description = description;
        floor.status = FacilityStatus.ACTIVE;
        return floor;
    }

    public void update(int floorNumber, String name, String description) {
        this.floorNumber = floorNumber;
        this.name = name;
        this.description = description;
    }

    public void deactivate() {
        status = FacilityStatus.INACTIVE;
    }

    public UUID getId() { return id; }
    public UUID getLibraryId() { return libraryId; }
    public int getFloorNumber() { return floorNumber; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public FacilityStatus getStatus() { return status; }
}
