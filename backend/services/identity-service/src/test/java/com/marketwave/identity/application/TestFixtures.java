package com.marketwave.identity.application;

import com.marketwave.identity.application.port.AccessTokenIssuer;
import com.marketwave.identity.application.port.DealerSites;
import com.marketwave.identity.domain.User;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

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
                "http://localhost:3000", "http://{handle}.localhost:3000", "MarketWave <no-reply@marketwave.test>",
                new IdentityProperties.Keys("test-encryption-secret-at-least-32-characters", Duration.ofDays(30)),
                new IdentityProperties.RefreshCookie("mw_refresh", "/api/v1/auth", false),
                new IdentityProperties.Google(""),
                new IdentityProperties.BootstrapAdmin(null, null));
    }

    public static User user() {
        return User.register("rajiv@example.com", "{noop}Colombo2026", "Rajiv", "Perera", null, "LK", "Colombo", false);
    }

    /** Dealer websites: Colombo Prestige takes customer accounts, Kandy Hill has switched them off. */
    public static final DealerSites.DealerSite COLOMBO = new DealerSites.DealerSite(
            UUID.fromString("0193a8f0-0000-7000-8000-00000000c010"), "colombo-prestige", "Colombo Prestige Motors",
            null, "sales@colombo.example", "#be3f0c", true, null, "http://colombo-prestige.localhost:3000");
    public static final DealerSites.DealerSite KANDY = new DealerSites.DealerSite(
            UUID.fromString("0193a8f0-0000-7000-8000-00000000c020"), "kandy-hill", "Kandy Hill Autos",
            null, null, "#1d4ed8", false, null, "http://kandy-hill.localhost:3000");

    public static DealerSites dealerSites() {
        Map<String, DealerSites.DealerSite> sites = Map.of(COLOMBO.handle(), COLOMBO, KANDY.handle(), KANDY);
        return new DealerSites() {
            @Override
            public Optional<DealerSite> find(String handle) {
                return Optional.ofNullable(sites.get(handle));
            }

            @Override
            public String urlOf(String handle) {
                return "http://" + handle + ".localhost:3000";
            }
        };
    }

    public static CustomerSites customerSites() {
        return new CustomerSites(dealerSites(), properties());
    }

    public static AccessTokenIssuer stubIssuer() {
        return user -> new AccessTokenIssuer.IssuedAccessToken("access-" + user.getId(), NOW.plus(Duration.ofMinutes(15)));
    }
}
