package com.marketwave.identity.domain.event;

import java.util.UUID;

/** A moderator suspended the account; listing-service hides the user's ads. */
public record UserSuspended(UUID userId, String reason, UUID suspendedBy) implements IdentityEvent {
}
