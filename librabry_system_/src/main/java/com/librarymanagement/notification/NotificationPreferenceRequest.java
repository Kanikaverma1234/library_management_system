package com.librarymanagement.notification;

import jakarta.validation.constraints.NotNull;

public record NotificationPreferenceRequest(
        @NotNull Boolean inAppEnabled,
        @NotNull Boolean emailEnabled
) {
}
