package com.marketwave.commons.events.outbox;

import com.marketwave.commons.events.DomainEvent;

/** Publishes domain events reliably: they reach Kafka if and only if the surrounding transaction commits. */
public interface DomainEventPublisher {

    void publish(String topic, DomainEvent event);
}
