package com.marketwave.commons.events.consumer;

import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.UUID;

/** The consumer-side "inbox": remembers which events each consumer has already applied. */
public class ProcessedEventStore {

    private final JdbcClient jdbc;

    public ProcessedEventStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Claims the event for this consumer. Returns false if it was already processed. The
     * primary key makes this safe under concurrency: two redeliveries racing each other
     * cannot both insert the row.
     */
    public boolean markProcessed(UUID eventId, String consumer) {
        int inserted = jdbc.sql("""
                        INSERT INTO processed_events (event_id, consumer) VALUES (:eventId, :consumer)
                        ON CONFLICT DO NOTHING
                        """)
                .param("eventId", eventId)
                .param("consumer", consumer)
                .update();
        return inserted == 1;
    }
}
