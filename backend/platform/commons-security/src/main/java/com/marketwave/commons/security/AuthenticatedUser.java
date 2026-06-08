package com.marketwave.commons.security;

import java.util.Set;
import java.util.UUID;

/**
 * The caller behind a request, read from the verified JWT. Controllers declare it as a
 * parameter ({@code AuthenticatedUser user}, or {@code Optional<AuthenticatedUser>} on
 * endpoints that also serve anonymous visitors).
 */
public record AuthenticatedUser(UUID id, String email, String displayName, Set<String> roles, boolean emailVerified) {

    public AuthenticatedUser {
        roles = Set.copyOf(roles);
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public boolean isAdmin() {
        return hasRole(Roles.ADMIN);
    }

    public boolean isStaff() {
        return hasRole(Roles.ADMIN) || hasRole(Roles.MODERATOR);
    }
}
