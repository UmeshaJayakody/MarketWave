package com.marketwave.notification.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class QueuedEmailTest {

    private static final Instant NOW = Instant.parse("2026-06-29T08:00:00Z");

    private QueuedEmail email() {
        return new QueuedEmail(UUID.randomUUID(), Category.LISTINGS, QueuedEmail.Delivery.IMMEDIATE, "Subject",
                "Headline", "Body", "/ads/x", "View", null, NOW);
    }

    @Test
    void failuresAreRetriedLaterAndLaterThenGivenUp() {
        QueuedEmail email = email();

        email.failed("Connection refused", NOW);
        assertThat(email.getSendAfter()).isEqualTo(NOW.plus(Duration.ofMinutes(1)));
        email.failed("Connection refused", NOW);
        assertThat(email.getSendAfter()).isEqualTo(NOW.plus(Duration.ofMinutes(4)));
        email.failed("Connection refused", NOW);
        email.failed("Connection refused", NOW);
        assertThat(email.getStatus()).isEqualTo(QueuedEmail.Status.PENDING);

        email.failed("Connection refused", NOW);
        assertThat(email.getStatus()).isEqualTo(QueuedEmail.Status.FAILED);
        assertThat(email.getAttempts()).isEqualTo(QueuedEmail.MAX_ATTEMPTS);
    }

    @Test
    void longTextFromOtherServicesIsCutToFit() {
        QueuedEmail email = new QueuedEmail(UUID.randomUUID(), Category.LISTINGS, QueuedEmail.Delivery.IMMEDIATE,
                "s".repeat(300), "h", null, null, null, null, NOW);

        assertThat(email.getSubject()).hasSize(200).endsWith("…");
    }
}
