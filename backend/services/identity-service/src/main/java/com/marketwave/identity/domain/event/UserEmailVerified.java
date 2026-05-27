package com.marketwave.identity.domain.event;

import java.util.UUID;

/** The user proved they own their email; some actions (posting ads) require this. */
public record UserEmailVerified(UUID userId, String email) implements IdentityEvent {
}
