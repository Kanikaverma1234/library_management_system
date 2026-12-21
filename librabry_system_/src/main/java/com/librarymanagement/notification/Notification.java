package com.librarymanagement.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "library_id")
    private UUID libraryId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationChannel channel;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 20)
    private NotificationDeliveryStatus deliveryStatus;

    @Column(name = "deduplication_key")
    private String deduplicationKey;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected Notification() {
    }

    public static Notification create(
            UUID userId,
            UUID libraryId,
            NotificationType type,
            NotificationChannel channel,
            String title,
            String message,
            NotificationDeliveryStatus deliveryStatus,
            String deduplicationKey
    ) {
        Notification notification = new Notification();
        notification.userId = userId;
        notification.libraryId = libraryId;
        notification.type = type;
        notification.channel = channel;
        notification.title = title;
        notification.message = message;
        notification.deliveryStatus = deliveryStatus;
        notification.deduplicationKey = deduplicationKey;
        return notification;
    }

    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = now;
        }
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getLibraryId() { return libraryId; }
    public NotificationType getType() { return type; }
    public NotificationChannel getChannel() { return channel; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public NotificationDeliveryStatus getDeliveryStatus() { return deliveryStatus; }
    public String getDeduplicationKey() { return deduplicationKey; }
    public Instant getReadAt() { return readAt; }
    public Instant getCreatedAt() { return createdAt; }
}
