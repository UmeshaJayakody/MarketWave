package com.marketwave.commons.events.outbox;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * {@code marketwave.outbox.*}: relay tuning. {@code relayEnabled=false} keeps the publisher
 * (events still go into the table) but skips the scheduled relay, which tests use.
 */
@ConfigurationProperties("marketwave.outbox")
public record OutboxProperties(Boolean relayEnabled, Integer batchSize, Duration sendTimeout, Duration retention) {

    public OutboxProperties {
        relayEnabled = relayEnabled == null || relayEnabled;
        batchSize = batchSize == null ? 100 : batchSize;
        sendTimeout = sendTimeout == null ? Duration.ofSeconds(10) : sendTimeout;
        retention = retention == null ? Duration.ofDays(7) : retention;
    }
}
