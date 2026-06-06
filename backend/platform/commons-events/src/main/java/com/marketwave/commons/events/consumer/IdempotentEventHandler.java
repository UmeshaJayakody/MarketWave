package com.marketwave.commons.events.consumer;

import com.marketwave.commons.events.EventEnvelope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Template Method base for Kafka consumers: parse the envelope, claim it in the inbox and
 * apply it, all in <em>one</em> database transaction. If applying fails, the inbox row
 * rolls back too, so the redelivered message is processed again rather than skipped.
 * <p>
 * The transaction is opened programmatically ({@link TransactionTemplate}) on purpose: a
 * {@code @Transactional} method called from the same class's {@code @KafkaListener} method
 * would bypass the Spring proxy (self-invocation) and silently run without a transaction.
 * <pre>{@code
 * @Component
 * class ListingEventsConsumer extends IdempotentEventHandler {
 *     ListingEventsConsumer(EventHandlerSupport support) { super(support); }
 *
 *     @KafkaListener(topics = Topics.LISTING_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
 *     void onMessage(String message) { handle(message); }
 *
 *     protected String consumerName() { return "search.listing-projector"; }
 *
 *     protected void apply(EventEnvelope event) {
 *         switch (event.eventType()) { case "ListingPublished" -> ...; default -> { } }
 *     }
 * }
 * }</pre>
 */
public abstract class IdempotentEventHandler {

    private static final Logger log = LoggerFactory.getLogger(IdempotentEventHandler.class);

    private final ProcessedEventStore processedEvents;
    private final TransactionTemplate transactionTemplate;
    protected final JsonMapper jsonMapper;

    protected IdempotentEventHandler(EventHandlerSupport support) {
        this.processedEvents = support.processedEvents();
        this.transactionTemplate = support.transactionTemplate();
        this.jsonMapper = support.jsonMapper();
    }

    /** Call from the {@code @KafkaListener} method with the raw record value. */
    public final void handle(String message) {
        EventEnvelope event = EventEnvelope.parse(jsonMapper, message);
        transactionTemplate.executeWithoutResult(status -> {
            if (!processedEvents.markProcessed(event.eventId(), consumerName())) {
                log.debug("Skipping duplicate event {} ({}) for {}", event.eventId(), event.eventType(), consumerName());
                return;
            }
            apply(event);
        });
    }

    /** Stable name of this consumer; part of the inbox key. */
    protected abstract String consumerName();

    /** Applies one event. Ignore event types this consumer does not care about. */
    protected abstract void apply(EventEnvelope event);
}
