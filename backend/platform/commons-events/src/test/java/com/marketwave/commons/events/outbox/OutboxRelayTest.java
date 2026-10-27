package com.marketwave.commons.events.outbox;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    @Mock
    private OutboxStore store;

    @Mock
    private KafkaTemplate<String, String> kafka;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final MutableClock clock = new MutableClock();
    private OutboxRelay relay;

    @BeforeEach
    void setUp() {
        relay = new OutboxRelay(store, kafka, jsonMapper, OutboxTracing.NOOP,
                new OutboxProperties(true, 100, null, null), clock);
    }

    @Test
    void sendsEnvelopeKeyedByAggregateAndMarksPublished() {
        OutboxStore.PendingEvent event = pending(1, "ad-1");
        when(store.fetchPending(100)).thenReturn(List.of(event));
        when(kafka.send(any(ProducerRecord.class))).thenReturn(acked());

        relay.relayPending();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<ProducerRecord<String, String>> sent = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafka).send(sent.capture());
        ProducerRecord<String, String> record = sent.getValue();
        assertThat(record.topic()).isEqualTo("marketwave.listing.events");
        assertThat(record.key()).isEqualTo("ad-1");

        JsonNode envelope = jsonMapper.readTree(record.value());
        assertThat(envelope.get("eventId").asString()).isEqualTo(event.eventId().toString());
        assertThat(envelope.get("eventType").asString()).isEqualTo("ListingPublished");
        assertThat(envelope.get("payload").get("price").asInt()).isEqualTo(4_500_000);
        verify(store).markPublished(1);
    }

    @Test
    void stopsAtFirstFailureSoLaterEventsCannotOvertakeIt() {
        when(store.fetchPending(100)).thenReturn(List.of(pending(1, "ad-1"), pending(2, "ad-1")));
        when(kafka.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        relay.relayPending();

        InOrder order = inOrder(store);
        order.verify(store).markFailed(anyLong(), anyString());
        verify(store, never()).markPublished(anyLong());
        verify(kafka).send(any(ProducerRecord.class));
    }

    @Test
    void backsOffAfterAFailureInsteadOfRetryingEveryPoll() {
        when(store.fetchPending(100)).thenReturn(List.of(pending(1, "ad-1")));
        when(kafka.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        relay.relayPending();
        relay.relayPending();
        verify(store, times(1)).fetchPending(100);

        clock.advance(java.time.Duration.ofSeconds(2));
        relay.relayPending();
        verify(store, times(2)).fetchPending(100);
    }

    static final class MutableClock extends java.time.Clock {
        private Instant now = Instant.parse("2026-06-05T10:00:00Z");

        void advance(java.time.Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public java.time.ZoneId getZone() {
            return java.time.ZoneOffset.UTC;
        }

        @Override
        public java.time.Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private static OutboxStore.PendingEvent pending(long id, String aggregateId) {
        return new OutboxStore.PendingEvent(id, UUID.randomUUID(), "marketwave.listing.events", "listing",
                aggregateId, "ListingPublished", "{\"price\":4500000}", null, null, Instant.now());
    }

    private static CompletableFuture<SendResult<String, String>> acked() {
        return CompletableFuture.completedFuture(null);
    }
}
