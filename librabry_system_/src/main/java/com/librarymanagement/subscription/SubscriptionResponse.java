package com.librarymanagement.subscription;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SubscriptionResponse(
        UUID id,
        UUID candidateId,
        UUID libraryId,
        UUID planId,
        int durationDays,
        BigDecimal price,
        Instant startsAt,
        Instant expiresAt,
        Instant graceEndsAt,
        SubscriptionStatus status
) {
    public static SubscriptionResponse from(CandidateSubscription subscription) {
        return new SubscriptionResponse(
                subscription.getId(),
                subscription.getCandidateId(),
                subscription.getLibraryId(),
                subscription.getPlanId(),
                subscription.getDurationDays(),
                subscription.getPriceSnapshot(),
                subscription.getStartsAt(),
                subscription.getExpiresAt(),
                subscription.getExpiresAt().plusSeconds(3 * 24 * 60 * 60L),
                subscription.getStatus()
        );
    }
}
