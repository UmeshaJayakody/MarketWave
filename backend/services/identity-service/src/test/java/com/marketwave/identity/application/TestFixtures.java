package com.marketwave.identity.application;

import com.marketwave.identity.application.port.AccessTokenIssuer;
import com.marketwave.identity.domain.User;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

/** Shared test data: fixed clock, default properties, a stub token issuer. */
public final class TestFixtures {

    public static final Instant NOW = Instant.parse("2026-05-28T09:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private TestFixtures() {
    }

    public static IdentityProperties properties() {
        return new IdentityProperties(
                "https://marketwave.test", "marketwave-api",
                Duration.ofMinutes(15), Duration.ofDays(30), Duration.ofDays(90), Duration.ofSeconds(15),
                Duration.ofHours(24), Duration.ofMinutes(30),
                5, Duration.ofMinutes(15),
                "http://localhost:3000", "MarketWave <no-reply@marketwave.test>",
                new IdentityProperties.Keys("test-encryption-secret-at-least-32-characters", Duration.ofDays(30)),
                new IdentityProperties.RefreshCookie("mw_refresh", "/api/v1/auth", false),
                new IdentityProperties.Google(""),
                new IdentityProperties.BootstrapAdmin(null, null));
    }

    public static User user() {
        return User.register("rajiv@example.com", "{noop}Colombo2026", "Rajiv", "Perera", null, "LK", "Colombo", false);
    }

    public static AccessTokenIssuer stubIssuer() {
        return user -> new AccessTokenIssuer.IssuedAccessToken("access-" + user.getId(), NOW.plus(Duration.ofMinutes(15)));
    }
}
