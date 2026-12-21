package com.librarymanagement.subscription;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "candidate_trials")
public class CandidateTrial {

    @Id
    @Column(name = "candidate_id")
    private UUID candidateId;

    @Column(name = "library_id", nullable = false)
    private UUID libraryId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TrialStatus status;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected CandidateTrial() {
    }

    public static CandidateTrial start(UUID candidateId, UUID libraryId, Instant start) {
        CandidateTrial trial = new CandidateTrial();
        trial.candidateId = candidateId;
        trial.libraryId = libraryId;
        trial.startedAt = start;
        trial.expiresAt = start.plusSeconds(48 * 60 * 60);
        trial.status = TrialStatus.ACTIVE;
        return trial;
    }

    public void expire() {
        status = TrialStatus.EXPIRED;
    }

    public UUID getCandidateId() { return candidateId; }
    public UUID getLibraryId() { return libraryId; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public TrialStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
