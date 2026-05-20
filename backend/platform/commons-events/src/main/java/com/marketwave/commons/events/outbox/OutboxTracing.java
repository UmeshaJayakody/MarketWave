package com.marketwave.commons.events.outbox;

/**
 * Carries the request's trace across the outbox hop. The publisher saves the current trace
 * and span IDs with the event; the relay later sends inside a span parented to them, so
 * Zipkin shows one trace from the HTTP request through Kafka to every consumer, even though
 * the actual send happens later on a scheduler thread.
 */
public interface OutboxTracing {

    record TraceIds(String traceId, String spanId) {
    }

    /** IDs of the active span, or null when tracing is off or no span is active. */
    TraceIds current();

    /** Runs {@code send} inside a span that continues the stored trace, if there is one. */
    void runInStoredTrace(String traceId, String spanId, String spanName, Runnable send);

    OutboxTracing NOOP = new OutboxTracing() {
        @Override
        public TraceIds current() {
            return null;
        }

        @Override
        public void runInStoredTrace(String traceId, String spanId, String spanName, Runnable send) {
            send.run();
        }
    };
}
