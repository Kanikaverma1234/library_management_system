package com.librarymanagement.notification;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        UUID libraryId,
        NotificationType type,
        NotificationChannel channel,
        String title,
        String message,
        NotificationDeliveryStatus deliveryStatus,
        Instant readAt,
        Instant createdAt
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(), notification.getLibraryId(), notification.getType(),
                notification.getChannel(), notification.getTitle(), notification.getMessage(),
                notification.getDeliveryStatus(), notification.getReadAt(), notification.getCreatedAt()
        );
    }
}
