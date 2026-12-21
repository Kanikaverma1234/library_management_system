package com.librarymanagement.subscription;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SubscriptionPlanResponse(
        UUID id,
        UUID libraryId,
        String name,
        int durationDays,
        BigDecimal price,
        String description,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static SubscriptionPlanResponse from(SubscriptionPlan plan) {
        return new SubscriptionPlanResponse(
                plan.getId(), plan.getLibraryId(), plan.getName(), plan.getDurationDays(), plan.getPrice(),
                plan.getDescription(), plan.isActive(), plan.getCreatedAt(), plan.getUpdatedAt()
        );
    }
}
