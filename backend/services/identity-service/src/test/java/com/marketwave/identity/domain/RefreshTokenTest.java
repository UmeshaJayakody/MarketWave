package com.marketwave.identity.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RefreshTokenTest {

    private final Instant start = Instant.parse("2026-05-01T00:00:00Z");
    private final Duration ttl = Duration.ofDays(30);
    private final Duration maxAge = Duration.ofDays(90);

    @Test
    void successorStaysInTheSameFamily() {
        RefreshToken first = RefreshToken.startSession(UUID.randomUUID(), "h1", start, ttl, "Chrome", "1.2.3.4");

        RefreshToken next = first.successor("h2", start.plus(Duration.ofDays(1)), ttl, maxAge, "Chrome", "1.2.3.4");

        assertThat(next.getFamilyId()).isEqualTo(first.getFamilyId());
        assertThat(next.getSessionStartedAt()).isEqualTo(start);
        assertThat(next.getExpiresAt()).isEqualTo(start.plus(Duration.ofDays(31)));
    }

    @Test
    void sessionCannotOutliveItsMaximumAge() {
        RefreshToken first = RefreshToken.startSession(UUID.randomUUID(), "h1", start, ttl, null, null);

        RefreshToken late = first.successor("h2", start.plus(Duration.ofDays(85)), ttl, maxAge, null, null);

        assertThat(late.getExpiresAt()).isEqualTo(start.plus(maxAge));
    }

    @Test
    void graceWindowCoversOnlyRecentRotations() {
        RefreshToken token = RefreshToken.startSession(UUID.randomUUID(), "h1", start, ttl, null, null);
        token.markRotated(UUID.randomUUID(), start);

        assertThat(token.wasRotatedWithin(Duration.ofSeconds(15), start.plusSeconds(10))).isTrue();
        assertThat(token.wasRotatedWithin(Duration.ofSeconds(15), start.plusSeconds(20))).isFalse();
    }

    @Test
    void plainRevocationIsNeverGraceful() {
        RefreshToken token = RefreshToken.startSession(UUID.randomUUID(), "h1", start, ttl, null, null);
        token.revoke(start);

        assertThat(token.wasRotatedWithin(Duration.ofSeconds(15), start.plusSeconds(1))).isFalse();
    }

    @Test
    void longUserAgentIsTruncated() {
        RefreshToken token = RefreshToken.startSession(UUID.randomUUID(), "h", start, ttl, "x".repeat(1000), null);

        assertThat(token.getUserAgent()).hasSize(300);
    }
}
