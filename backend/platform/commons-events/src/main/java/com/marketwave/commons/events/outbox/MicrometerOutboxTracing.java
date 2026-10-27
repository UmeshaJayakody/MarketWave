package com.marketwave.commons.events.outbox;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;

/** {@link OutboxTracing} backed by Micrometer Tracing (Brave/Zipkin in this project). */
public class MicrometerOutboxTracing implements OutboxTracing {

    private final Tracer tracer;

    public MicrometerOutboxTracing(Tracer tracer) {
        this.tracer = tracer;
    }

    @Override
    public TraceIds current() {
        Span span = tracer.currentSpan();
        if (span == null) {
            return null;
        }
        return new TraceIds(span.context().traceId(), span.context().spanId());
    }

    @Override
    public void runInStoredTrace(String traceId, String spanId, String spanName, Runnable send) {
        if (traceId == null || spanId == null) {
            send.run();
            return;
        }
        TraceContext parent = tracer.traceContextBuilder()
                .traceId(traceId)
                .spanId(spanId)
                .sampled(true)
                .build();
        Span span = tracer.spanBuilder().setParent(parent).name(spanName).start();
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            send.run();
        } catch (RuntimeException e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }
}
