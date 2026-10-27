package com.marketwave.commons.events;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/**
 * The JSON message every MarketWave event travels in. Consumers read the envelope, pick a
 * handler by {@code eventType}, and map {@code payload} onto their <em>own</em> record type
 * (tolerant reader), so producer and consumer do not share Java classes and can evolve
 * independently as long as fields are only ever added.
 */
public record EventEnvelope(
        UUID eventId,
        String eventType,
        String aggregateType,
        String aggregateId,
        Instant occurredAt,
        JsonNode payload) {

    public <T> T payloadAs(JsonMapper jsonMapper, Class<T> type) {
        return jsonMapper.treeToValue(payload, type);
    }

    public static EventEnvelope parse(JsonMapper jsonMapper, String json) {
        try {
            return jsonMapper.readValue(json, EventEnvelope.class);
        } catch (JacksonException e) {
            throw new NonRetryableEventException("Malformed event envelope", e);
        }
    }
}
