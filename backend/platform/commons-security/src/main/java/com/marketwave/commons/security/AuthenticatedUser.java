package com.marketwave.commons.security;

import java.util.Set;
import java.util.UUID;

/**
 * The caller behind a request, read from the verified JWT. Controllers declare it as a
 * parameter ({@code AuthenticatedUser user}, or {@code Optional<AuthenticatedUser>} on
 * endpoints that also serve anonymous visitors).
 *
 * @param site the store whose website the account belongs to (a dealer's customer), or null
 *             for a MarketWave account
 */
public record AuthenticatedUser(UUID id, String email, String displayName, Set<String> roles, boolean emailVerified,
                                UUID site) {

    public AuthenticatedUser {
        roles = Set.copyOf(roles);
    }

    /** A MarketWave account. */
    public AuthenticatedUser(UUID id, String email, String displayName, Set<String> roles, boolean emailVerified) {
        this(id, email, displayName, roles, emailVerified, null);
    }

    /** A customer of one dealer's website, who can only act on that dealer's things. */
    public boolean isCustomer() {
        return site != null;
    }

    /** Whether a customer may act on something of this store; MarketWave accounts always may. */
    public boolean mayUseStore(UUID storeId) {
        return site == null || site.equals(storeId);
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
