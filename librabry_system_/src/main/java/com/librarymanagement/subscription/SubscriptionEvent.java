package com.librarymanagement.subscription;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "subscription_events")
public class SubscriptionEvent {

    @Id
    private UUID id;

    @Column(name = "subscription_id", nullable = false)
    private UUID subscriptionId;

    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType;

    @Column(name = "previous_expiry")
    private Instant previousExpiry;

    @Column(name = "new_expiry")
    private Instant newExpiry;

    @Column(columnDefinition = "text")
    private String details;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected SubscriptionEvent() {
    }

    public static SubscriptionEvent create(
            UUID subscriptionId, String eventType, Instant previousExpiry,
            Instant newExpiry, String details, UUID actorUserId
    ) {
        SubscriptionEvent event = new SubscriptionEvent();
        event.id = UUID.randomUUID();
        event.subscriptionId = subscriptionId;
        event.eventType = eventType;
        event.previousExpiry = previousExpiry;
        event.newExpiry = newExpiry;
        event.details = details;
        event.actorUserId = actorUserId;
        return event;
    }

    public UUID getId() { return id; }
    public UUID getSubscriptionId() { return subscriptionId; }
    public String getEventType() { return eventType; }
    public Instant getPreviousExpiry() { return previousExpiry; }
    public Instant getNewExpiry() { return newExpiry; }
    public String getDetails() { return details; }
    public UUID getActorUserId() { return actorUserId; }
    public Instant getCreatedAt() { return createdAt; }
}
