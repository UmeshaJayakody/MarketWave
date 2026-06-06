package com.marketwave.commons.events.outbox;

import com.marketwave.commons.events.Topics;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Moves committed outbox rows to Kafka.
 * <p>
 * Every replica schedules this job, but ShedLock lets only one run it at a time
 * (leader-follower), which keeps events in commit order. Delivery is at-least-once: a
 * crash between the Kafka ack and {@code markPublished} resends the event, and consumers
 * deduplicate on {@code eventId}. On a send failure the batch stops, so a later event for
 * the same aggregate cannot overtake an earlier one, and the relay backs off exponentially
 * (up to 30s) instead of hammering a broker that is down.
 */
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final Duration FIRST_BACKOFF = Duration.ofSeconds(1);
    private static final Duration MAX_BACKOFF = Duration.ofSeconds(30);

    private final OutboxStore store;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper jsonMapper;
    private final OutboxTracing tracing;
    private final OutboxProperties properties;
    private final Clock clock;

    private Duration backoff = Duration.ZERO;
    private Instant pausedUntil = Instant.MIN;

    public OutboxRelay(OutboxStore store, KafkaTemplate<String, String> kafka, JsonMapper jsonMapper,
                       OutboxTracing tracing, OutboxProperties properties, Clock clock) {
        this.store = store;
        this.kafka = kafka;
        this.jsonMapper = jsonMapper;
        this.tracing = tracing;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${marketwave.outbox.poll-interval-ms:500}")
    @SchedulerLock(name = "outbox-relay", lockAtMostFor = "PT1M")
    public void relayPending() {
        if (clock.instant().isBefore(pausedUntil)) {
            return;
        }
        List<OutboxStore.PendingEvent> batch = store.fetchPending(properties.batchSize());
        for (OutboxStore.PendingEvent event : batch) {
            try {
                tracing.runInStoredTrace(event.traceId(), event.spanId(), "outbox " + event.eventType(),
                        () -> send(event));
                store.markPublished(event.id());
            } catch (RuntimeException e) {
                store.markFailed(event.id(), rootMessage(e));
                backOff(event, e);
                return;
            }
        }
        backoff = Duration.ZERO;
    }

    @Scheduled(cron = "${marketwave.outbox.cleanup-cron:0 30 3 * * *}")
    @SchedulerLock(name = "outbox-cleanup", lockAtMostFor = "PT10M")
    public void deleteOldPublishedEvents() {
        int deleted = store.deletePublishedOlderThan(properties.retention());
        if (deleted > 0) {
            log.info("Deleted {} published outbox events older than {}", deleted, properties.retention());
        }
    }

    private void backOff(OutboxStore.PendingEvent event, RuntimeException error) {
        boolean firstFailure = backoff.isZero();
        backoff = firstFailure ? FIRST_BACKOFF : min(backoff.multipliedBy(2), MAX_BACKOFF);
        pausedUntil = clock.instant().plus(backoff);
        if (firstFailure) {
            log.warn("Outbox relay failed for event {} ({}); retrying with backoff", event.eventId(), event.eventType(), error);
        } else {
            log.warn("Outbox relay still failing for event {}: {}; next attempt in {}s",
                    event.eventId(), rootMessage(error), backoff.toSeconds());
        }
    }

    private void send(OutboxStore.PendingEvent event) {
        ObjectNode envelope = jsonMapper.createObjectNode();
        envelope.put("eventId", event.eventId().toString());
        envelope.put("eventType", event.eventType());
        envelope.put("aggregateType", event.aggregateType());
        envelope.put("aggregateId", event.aggregateId());
        envelope.put("occurredAt", event.occurredAt().toString());
        envelope.set("payload", jsonMapper.readTree(event.payloadJson()));

        ProducerRecord<String, String> record =
                new ProducerRecord<>(event.topic(), event.aggregateId(), jsonMapper.writeValueAsString(envelope));
        record.headers().add(Topics.HEADER_EVENT_TYPE, event.eventType().getBytes(StandardCharsets.UTF_8));
        record.headers().add(Topics.HEADER_EVENT_ID, event.eventId().toString().getBytes(StandardCharsets.UTF_8));

        try {
            kafka.send(record).get(properties.sendTimeout().toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing " + event.eventId(), e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Kafka did not acknowledge " + event.eventId(), e);
        }
    }

    private static Duration min(Duration a, Duration b) {
        return a.compareTo(b) <= 0 ? a : b;
    }

    private static String rootMessage(Throwable error) {
        Throwable root = error;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getClass().getSimpleName() + ": " + root.getMessage();
    }
}
