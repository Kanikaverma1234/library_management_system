package com.librarymanagement.subscription;

import java.time.Instant;
import java.util.UUID;

public record TrialResponse(UUID candidateId, UUID libraryId, Instant startedAt, Instant expiresAt, TrialStatus status) {
    public static TrialResponse from(CandidateTrial trial) {
        return new TrialResponse(
                trial.getCandidateId(), trial.getLibraryId(), trial.getStartedAt(),
                trial.getExpiresAt(), trial.getStatus()
        );
    }
}
