package com.marketwave.chat.application.realtime;

import java.util.List;
import java.util.UUID;

/** One event for one user. */
public record Delivery(UUID userId, RealtimeEvent event) {

    /** Published inside a transaction; pushed only once it commits (see {@link RealtimeDispatcher}). */
    public record Batch(List<Delivery> deliveries) {
    }

    /**
     * One event for everyone watching a public topic, e.g. {@code /topic/auctions/{id}}
     * (anyone signed in may subscribe; nothing private goes there).
     */
    public record Broadcast(String destination, RealtimeEvent event) {
    }
}
