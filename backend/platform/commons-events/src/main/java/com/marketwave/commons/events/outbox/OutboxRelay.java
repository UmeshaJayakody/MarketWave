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
 * the same aggregate cannot overtake an earlier one.
 */
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxStore store;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper jsonMapper;
    private final OutboxTracing tracing;
    private final OutboxProperties properties;

    public OutboxRelay(OutboxStore store, KafkaTemplate<String, String> kafka, JsonMapper jsonMapper,
                       OutboxTracing tracing, OutboxProperties properties) {
        this.store = store;
        this.kafka = kafka;
        this.jsonMapper = jsonMapper;
        this.tracing = tracing;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${marketwave.outbox.poll-interval-ms:500}")
    @SchedulerLock(name = "outbox-relay", lockAtMostFor = "PT1M")
    public void relayPending() {
        List<OutboxStore.PendingEvent> batch = store.fetchPending(properties.batchSize());
        for (OutboxStore.PendingEvent event : batch) {
            try {
                tracing.runInStoredTrace(event.traceId(), event.spanId(), "outbox " + event.eventType(),
                        () -> send(event));
                store.markPublished(event.id());
            } catch (RuntimeException e) {
                log.warn("Outbox relay failed for event {} ({}); will retry", event.eventId(), event.eventType(), e);
                store.markFailed(event.id(), e.getMessage());
                return;
            }
        }
    }

    @Scheduled(cron = "${marketwave.outbox.cleanup-cron:0 30 3 * * *}")
    @SchedulerLock(name = "outbox-cleanup", lockAtMostFor = "PT10M")
    public void deleteOldPublishedEvents() {
        int deleted = store.deletePublishedOlderThan(properties.retention());
        if (deleted > 0) {
            log.info("Deleted {} published outbox events older than {}", deleted, properties.retention());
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
}
