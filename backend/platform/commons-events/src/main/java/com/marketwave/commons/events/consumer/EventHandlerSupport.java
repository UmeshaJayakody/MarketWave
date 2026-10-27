package com.marketwave.commons.events.consumer;

import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/** Collaborators every {@link IdempotentEventHandler} needs, bundled so subclasses have a one-argument constructor. */
public record EventHandlerSupport(ProcessedEventStore processedEvents, TransactionTemplate transactionTemplate,
                                  JsonMapper jsonMapper) {
}
