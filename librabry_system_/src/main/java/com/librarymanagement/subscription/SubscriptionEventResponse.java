package com.librarymanagement.subscription;

import java.time.Instant;
import java.util.UUID;

public record SubscriptionEventResponse(
        UUID id,
        UUID subscriptionId,
        String eventType,
        Instant previousExpiry,
        Instant newExpiry,
        String details,
        Instant createdAt
) {
    public static SubscriptionEventResponse from(SubscriptionEvent event) {
        return new SubscriptionEventResponse(
                event.getId(), event.getSubscriptionId(), event.getEventType(),
                event.getPreviousExpiry(), event.getNewExpiry(), event.getDetails(), event.getCreatedAt()
        );
    }
}
