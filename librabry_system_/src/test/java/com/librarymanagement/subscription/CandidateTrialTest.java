package com.librarymanagement.subscription;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CandidateTrialTest {

    @Test
    void trialExpiresExactlyFortyEightHoursAfterStart() {
        Instant start = Instant.parse("2026-01-01T10:00:00Z");
        CandidateTrial trial = CandidateTrial.start(UUID.randomUUID(), UUID.randomUUID(), start);

        assertEquals(Duration.ofHours(48), Duration.between(trial.getStartedAt(), trial.getExpiresAt()));
    }
}
