package com.librarymanagement.subscription;

import jakarta.validation.constraints.Positive;

public record SubscriptionExtensionRequest(
        @Positive int additionalDays
) {
}
