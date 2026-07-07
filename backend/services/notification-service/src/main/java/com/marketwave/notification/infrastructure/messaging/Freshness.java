package com.marketwave.notification.infrastructure.messaging;

import com.marketwave.commons.events.EventEnvelope;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/**
 * Old news is not news. Consumers start from the beginning of each topic (so state like email
 * addresses can be rebuilt by replay), but a replay, or catching up after a long outage, must
 * not email people about matches from last month. Events older than this still update state;
 * they just do not notify anyone.
 */
@Component
public class Freshness {

    static final Duration MAX_AGE = Duration.ofHours(48);

    private final Clock clock;

    public Freshness(Clock clock) {
        this.clock = clock;
    }

    public boolean isNews(EventEnvelope event) {
        return event.occurredAt() == null || event.occurredAt().isAfter(clock.instant().minus(MAX_AGE));
    }
}
