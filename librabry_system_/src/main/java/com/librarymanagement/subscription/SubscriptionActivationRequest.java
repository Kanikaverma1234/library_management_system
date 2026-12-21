package com.librarymanagement.subscription;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SubscriptionActivationRequest(@NotNull UUID planId) {
}
