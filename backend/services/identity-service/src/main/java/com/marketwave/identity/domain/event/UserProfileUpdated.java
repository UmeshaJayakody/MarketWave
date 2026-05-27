package com.marketwave.identity.domain.event;

import java.util.UUID;

/** Name, location or avatar changed; services that denormalize these refresh their copy. */
public record UserProfileUpdated(UUID userId, String displayName, String country, String city, String avatarUrl) implements IdentityEvent {
}
