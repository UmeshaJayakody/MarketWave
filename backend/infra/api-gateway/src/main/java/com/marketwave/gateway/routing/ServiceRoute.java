package com.marketwave.gateway.routing;

import java.util.List;

/**
 * Which public paths each service owns. Adding a service means adding one entry here; the
 * gateway derives its route, circuit breaker, rate limit and API-docs proxy from it.
 * Paths must not overlap between entries (checked by ServiceRouteTest).
 */
public enum ServiceRoute {

    /** Endpoints that take a password or send email: strict per-IP limit against credential stuffing and spam. */
    IDENTITY_CREDENTIALS("identity-service", true,
            "/api/v1/auth/login", "/api/v1/auth/register", "/api/v1/auth/google", "/api/v1/auth/forgot-password",
            "/api/v1/auth/reset-password", "/api/v1/auth/verify-email/resend", "/api/v1/auth/password"),
    IDENTITY("identity-service", false,
            "/api/v1/auth/refresh", "/api/v1/auth/logout", "/api/v1/auth/verify-email", "/api/v1/auth/sessions/**",
            "/api/v1/me/**", "/api/v1/users/**", "/api/v1/admin/users/**", "/.well-known/jwks.json"),
    LISTING("listing-service", false,
            "/api/v1/ads/**", "/api/v1/taxonomy/**", "/api/v1/media/**", "/api/v1/garage/**",
            "/api/v1/moderation/**", "/api/v1/reports/**"),
    SEARCH("search-service", false,
            "/api/v1/search/**", "/api/v1/saved-searches/**", "/api/v1/wanted/**", "/api/v1/insights/**",
            "/api/v1/compare/**"),
    SITE("site-service", false,
            "/api/v1/stores/**", "/api/v1/sites/**", "/api/v1/blog/**", "/api/v1/themes/**"),
    CHAT("chat-service", false,
            "/api/v1/chat/**"),
    COMMERCE("commerce-service", false,
            "/api/v1/payments/**", "/api/v1/pricing/**", "/api/v1/entitlements/**", "/api/v1/preorders/**",
            "/api/v1/auctions/**"),
    NOTIFICATION("notification-service", false,
            "/api/v1/notifications/**"),
    STATION("station-service", false,
            "/api/v1/stations/**"),
    RENTAL("rental-service", false,
            "/api/v1/rentals/**"),
    /** Answers stream for up to two minutes: no retry, and no circuit-breaker time limit to cut them off. */
    ASSISTANT("assistant-service", false, true,
            "/api/v1/assistant/**");

    private final String serviceId;
    private final boolean strictRateLimit;
    private final boolean streaming;
    private final List<String> paths;

    ServiceRoute(String serviceId, boolean strictRateLimit, String... paths) {
        this(serviceId, strictRateLimit, false, paths);
    }

    ServiceRoute(String serviceId, boolean strictRateLimit, boolean streaming, String... paths) {
        this.serviceId = serviceId;
        this.strictRateLimit = strictRateLimit;
        this.streaming = streaming;
        this.paths = List.of(paths);
    }

    public String routeId() {
        return name().toLowerCase().replace('_', '-');
    }

    public String serviceId() {
        return serviceId;
    }

    public List<String> paths() {
        return paths;
    }

    public boolean isAuthSensitive() {
        return strictRateLimit;
    }

    /** Long-lived responses (server-sent events), which a retry or a time limit would break. */
    public boolean isStreaming() {
        return streaming;
    }
}
