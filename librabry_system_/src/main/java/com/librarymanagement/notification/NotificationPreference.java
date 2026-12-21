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
@Table(name = "notification_preferences")
public class NotificationPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private NotificationType type;

    @Column(name = "in_app_enabled", nullable = false)
    private boolean inAppEnabled;

    @Column(name = "email_enabled", nullable = false)
    private boolean emailEnabled;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private Instant updatedAt;

    protected NotificationPreference() {
    }

    public static NotificationPreference create(
            UUID userId, NotificationType type, boolean inAppEnabled, boolean emailEnabled
    ) {
        NotificationPreference preference = new NotificationPreference();
        preference.userId = userId;
        preference.type = type;
        preference.inAppEnabled = inAppEnabled;
        preference.emailEnabled = emailEnabled;
        return preference;
    }

    public void update(boolean inAppEnabled, boolean emailEnabled) {
        this.inAppEnabled = inAppEnabled;
        this.emailEnabled = emailEnabled;
    }

    public UUID getUserId() { return userId; }
    public NotificationType getType() { return type; }
    public boolean isInAppEnabled() { return inAppEnabled; }
    public boolean isEmailEnabled() { return emailEnabled; }
    public Instant getUpdatedAt() { return updatedAt; }
}
