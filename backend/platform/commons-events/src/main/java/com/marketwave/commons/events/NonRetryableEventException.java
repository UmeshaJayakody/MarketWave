package com.marketwave.commons.events;

/**
 * A message that will never succeed however often it is retried (malformed JSON, unknown
 * required reference...). The Kafka error handler sends it straight to the dead-letter topic.
 */
public class NonRetryableEventException extends RuntimeException {

    public NonRetryableEventException(String message) {
        super(message);
    }

    public NonRetryableEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
