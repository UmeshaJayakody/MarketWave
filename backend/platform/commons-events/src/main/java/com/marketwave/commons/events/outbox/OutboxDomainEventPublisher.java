package com.marketwave.commons.events.outbox;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.events.DomainEvent;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the event into {@code outbox_events} inside the caller's transaction.
 * <p>
 * {@code Propagation.MANDATORY} makes a missing transaction a programming error instead of
 * a silent dual write: if there were no transaction, the event could be stored while the
 * business change rolled back, or the other way round.
 */
public class OutboxDomainEventPublisher implements DomainEventPublisher {

    private final OutboxStore store;
    private final JsonMapper jsonMapper;
    private final OutboxTracing tracing;

    public OutboxDomainEventPublisher(OutboxStore store, JsonMapper jsonMapper, OutboxTracing tracing) {
        this.store = store;
        this.jsonMapper = jsonMapper;
        this.tracing = tracing;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(String topic, DomainEvent event) {
        OutboxTracing.TraceIds trace = tracing.current();
        store.insert(new OutboxStore.NewOutboxEvent(
                UuidV7.generate(),
                topic,
                event.aggregateType(),
                event.aggregateId(),
                event.eventType(),
                jsonMapper.writeValueAsString(event),
                trace == null ? null : trace.traceId(),
                trace == null ? null : trace.spanId()));
    }
}
