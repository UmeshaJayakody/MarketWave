package com.marketwave.commons.events.consumer;

import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.NonRetryableEventException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotentEventHandlerTest {

    @Mock
    private ProcessedEventStore processedEvents;

    @Mock
    private TransactionTemplate transactionTemplate;

    private final List<EventEnvelope> applied = new ArrayList<>();
    private RecordingHandler handler;

    class RecordingHandler extends IdempotentEventHandler {

        RecordingHandler(EventHandlerSupport support) {
            super(support);
        }

        @Override
        protected String consumerName() {
            return "test.consumer";
        }

        @Override
        protected void apply(EventEnvelope event) {
            applied.add(event);
        }
    }

    @BeforeEach
    void setUp() {
        handler = new RecordingHandler(new EventHandlerSupport(processedEvents, transactionTemplate,
                JsonMapper.builder().build()));
    }

    @Test
    void appliesFirstDeliveryAndSkipsDuplicates() {
        runCallbacksInline();
        UUID eventId = UUID.randomUUID();
        when(processedEvents.markProcessed(eq(eventId), eq("test.consumer"))).thenReturn(true, false);

        handler.handle(message(eventId));
        handler.handle(message(eventId));

        assertThat(applied).hasSize(1);
        assertThat(applied.getFirst().eventType()).isEqualTo("ListingPublished");
        assertThat(applied.getFirst().payload().get("title").asString()).isEqualTo("Toyota Aqua 2017");
    }

    @Test
    void malformedMessageIsNotRetryable() {
        assertThatThrownBy(() -> handler.handle("{not json"))
                .isInstanceOf(NonRetryableEventException.class);
    }

    @SuppressWarnings("unchecked")
    private void runCallbacksInline() {
        doAnswer(invocation -> {
            invocation.<Consumer<org.springframework.transaction.TransactionStatus>>getArgument(0)
                    .accept(new SimpleTransactionStatus());
            return null;
        }).when(transactionTemplate).executeWithoutResult(any(Consumer.class));
    }

    private static String message(UUID eventId) {
        return """
                {"eventId":"%s","eventType":"ListingPublished","aggregateType":"listing",
                 "aggregateId":"ad-1","occurredAt":"2026-05-19T10:00:00Z",
                 "payload":{"title":"Toyota Aqua 2017"}}
                """.formatted(eventId);
    }
}
