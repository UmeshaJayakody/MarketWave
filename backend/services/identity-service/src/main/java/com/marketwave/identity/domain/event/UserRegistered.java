package com.marketwave.identity.domain.event;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * A new account exists. Notification-service sends the welcome message; search and site services
 * cache the display name. {@code siteId} and {@code siteHandle} are set for a customer of a
 * dealer's website (null for MarketWave accounts).
 */
public record UserRegistered(UUID userId, String email, String displayName, String country, String city,
                             Set<String> roles, boolean emailVerified, Instant registeredAt, UUID siteId,
                             String siteHandle) implements IdentityEvent {
}
