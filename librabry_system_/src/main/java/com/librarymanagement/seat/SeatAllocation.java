package com.librarymanagement.seat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "seat_allocations")
public class SeatAllocation {

    @Id
    private UUID id;

    @Column(name = "library_id", nullable = false)
    private UUID libraryId;

    @Column(name = "candidate_id", nullable = false)
    private UUID candidateId;

    @Column(name = "seat_id", nullable = false)
    private UUID seatId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AllocationStatus status;

    @Column(name = "allocated_at", nullable = false)
    private Instant allocatedAt;

    @Column(name = "released_at")
    private Instant releasedAt;

    @Column(name = "release_reason", length = 255)
    private String releaseReason;

    protected SeatAllocation() {
    }

    public static SeatAllocation allocate(UUID libraryId, UUID candidateId, UUID seatId, Instant at) {
        SeatAllocation allocation = new SeatAllocation();
        allocation.id = UUID.randomUUID();
        allocation.libraryId = libraryId;
        allocation.candidateId = candidateId;
        allocation.seatId = seatId;
        allocation.status = AllocationStatus.ACTIVE;
        allocation.allocatedAt = at;
        return allocation;
    }

    public void release(Instant at, String reason) {
        status = AllocationStatus.RELEASED;
        releasedAt = at;
        releaseReason = reason;
    }

    public UUID getId() { return id; }
    public UUID getLibraryId() { return libraryId; }
    public UUID getCandidateId() { return candidateId; }
    public UUID getSeatId() { return seatId; }
    public AllocationStatus getStatus() { return status; }
    public Instant getAllocatedAt() { return allocatedAt; }
    public Instant getReleasedAt() { return releasedAt; }
    public String getReleaseReason() { return releaseReason; }
}
