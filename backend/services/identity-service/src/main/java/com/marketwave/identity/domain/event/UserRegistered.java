package com.marketwave.identity.domain.event;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** A new account exists. Notification-service sends the welcome message; search and site services cache the display name. */
public record UserRegistered(UUID userId, String email, String displayName, String country, String city, Set<String> roles, boolean emailVerified, Instant registeredAt) implements IdentityEvent {
}
