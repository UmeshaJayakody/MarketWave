package com.marketwave.gateway.routing;

import java.util.List;

/**
 * Which public paths each service owns. Adding a service means adding one entry here;
 * the gateway derives its route, circuit breaker, rate limit and API-docs proxy from it.
 */
public enum ServiceRoute {

    IDENTITY("identity-service",
            "/api/v1/auth/**", "/api/v1/users/**", "/api/v1/me/**", "/api/v1/admin/users/**", "/.well-known/jwks.json"),
    LISTING("listing-service",
            "/api/v1/ads/**", "/api/v1/taxonomy/**", "/api/v1/media/**", "/api/v1/garage/**",
            "/api/v1/moderation/**", "/api/v1/reports/**"),
    SEARCH("search-service",
            "/api/v1/search/**", "/api/v1/saved-searches/**", "/api/v1/order-requests/**", "/api/v1/insights/**"),
    SITE("site-service",
            "/api/v1/stores/**", "/api/v1/sites/**", "/api/v1/blog/**", "/api/v1/themes/**"),
    CHAT("chat-service",
            "/api/v1/chat/**"),
    COMMERCE("commerce-service",
            "/api/v1/payments/**", "/api/v1/pricing/**", "/api/v1/entitlements/**", "/api/v1/preorders/**",
            "/api/v1/auctions/**"),
    NOTIFICATION("notification-service",
            "/api/v1/notifications/**");

    private final String serviceId;
    private final List<String> paths;

    ServiceRoute(String serviceId, String... paths) {
        this.serviceId = serviceId;
        this.paths = List.of(paths);
    }

    public String serviceId() {
        return serviceId;
    }

    public List<String> paths() {
        return paths;
    }

    /** Auth endpoints get a much stricter rate limit to slow down credential stuffing. */
    public boolean isAuthSensitive() {
        return this == IDENTITY;
    }
}
