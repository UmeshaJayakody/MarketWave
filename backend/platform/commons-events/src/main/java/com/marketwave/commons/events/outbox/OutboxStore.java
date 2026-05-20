package com.marketwave.commons.events.outbox;

import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Plain-SQL access to {@code outbox_events}; JDBC joins the caller's JPA transaction. */
public class OutboxStore {

    private final JdbcClient jdbc;

    public OutboxStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record NewOutboxEvent(UUID eventId, String topic, String aggregateType, String aggregateId,
                                 String eventType, String payloadJson, String traceId, String spanId) {
    }

    public record PendingEvent(long id, UUID eventId, String topic, String aggregateType, String aggregateId,
                               String eventType, String payloadJson, String traceId, String spanId,
                               Instant occurredAt) {
    }

    void insert(NewOutboxEvent event) {
        jdbc.sql("""
                        INSERT INTO outbox_events
                            (event_id, topic, aggregate_type, aggregate_id, event_type, payload, trace_id, span_id)
                        VALUES (:eventId, :topic, :aggregateType, :aggregateId, :eventType,
                                CAST(:payload AS jsonb), :traceId, :spanId)
                        """)
                .param("eventId", event.eventId())
                .param("topic", event.topic())
                .param("aggregateType", event.aggregateType())
                .param("aggregateId", event.aggregateId())
                .param("eventType", event.eventType())
                .param("payload", event.payloadJson())
                .param("traceId", event.traceId())
                .param("spanId", event.spanId())
                .update();
    }

    List<PendingEvent> fetchPending(int limit) {
        return jdbc.sql("""
                        SELECT id, event_id, topic, aggregate_type, aggregate_id, event_type,
                               payload::text AS payload, trace_id, span_id, occurred_at
                        FROM outbox_events
                        WHERE published_at IS NULL
                        ORDER BY id
                        LIMIT :limit
                        """)
                .param("limit", limit)
                .query((rs, row) -> new PendingEvent(
                        rs.getLong("id"),
                        rs.getObject("event_id", UUID.class),
                        rs.getString("topic"),
                        rs.getString("aggregate_type"),
                        rs.getString("aggregate_id"),
                        rs.getString("event_type"),
                        rs.getString("payload"),
                        rs.getString("trace_id"),
                        rs.getString("span_id"),
                        rs.getTimestamp("occurred_at").toInstant()))
                .list();
    }

    void markPublished(long id) {
        jdbc.sql("UPDATE outbox_events SET published_at = now(), attempts = attempts + 1, last_error = NULL WHERE id = :id")
                .param("id", id)
                .update();
    }

    void markFailed(long id, String error) {
        jdbc.sql("UPDATE outbox_events SET attempts = attempts + 1, last_error = :error WHERE id = :id")
                .param("id", id)
                .param("error", error)
                .update();
    }

    int deletePublishedOlderThan(Duration retention) {
        return jdbc.sql("DELETE FROM outbox_events WHERE published_at < now() - CAST(:retention AS interval)")
                .param("retention", retention.toSeconds() + " seconds")
                .update();
    }

    /** Backlog size, exported as a gauge so a stuck relay shows up on the dashboard. */
    public long pendingCount() {
        return jdbc.sql("SELECT count(*) FROM outbox_events WHERE published_at IS NULL")
                .query(Long.class)
                .single();
    }
}
