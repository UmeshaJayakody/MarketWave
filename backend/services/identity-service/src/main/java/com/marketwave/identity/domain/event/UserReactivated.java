package com.marketwave.identity.domain.event;

import java.util.UUID;

/** A suspension was lifted. */
public record UserReactivated(UUID userId, UUID reactivatedBy) implements IdentityEvent {
}
