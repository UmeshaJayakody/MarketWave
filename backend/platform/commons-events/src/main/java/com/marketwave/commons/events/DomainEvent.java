package com.marketwave.commons.events;

/**
 * Implemented by each service's event records. Services declare a sealed interface that
 * extends this one, so consumers in the same service can switch over events exhaustively:
 * <pre>{@code
 * public sealed interface ListingEvent extends DomainEvent permits ListingPublished, ListingSold {}
 * }</pre>
 * Only the record components are serialized as the payload; these three methods become
 * envelope metadata.
 */
public interface DomainEvent {

    /** e.g. {@code ListingPublished}. Consumers route on it. */
    default String eventType() {
        return getClass().getSimpleName();
    }

    /** e.g. {@code listing}. */
    String aggregateType();

    /** The aggregate's ID; also the Kafka key, which keeps one aggregate's events in order. */
    String aggregateId();
}
