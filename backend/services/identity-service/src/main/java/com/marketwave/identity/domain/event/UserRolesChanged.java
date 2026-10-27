package com.marketwave.identity.domain.event;

import java.util.Set;
import java.util.UUID;

/** Roles changed (became a seller, granted moderator...). New access tokens carry them. */
public record UserRolesChanged(UUID userId, Set<String> roles) implements IdentityEvent {
}
