package com.librarymanagement.notification;

import java.time.Instant;

public record NotificationPreferenceResponse(
        NotificationType type,
        boolean inAppEnabled,
        boolean emailEnabled,
        Instant updatedAt
) {
    public static NotificationPreferenceResponse from(NotificationPreference preference) {
        return new NotificationPreferenceResponse(
                preference.getType(), preference.isInAppEnabled(), preference.isEmailEnabled(),
                preference.getUpdatedAt()
        );
    }
}
