package com.marketwave.assistant.infrastructure.messaging;

import com.marketwave.assistant.application.KnowledgeService;
import com.marketwave.assistant.infrastructure.clients.Json;
import com.marketwave.assistant.infrastructure.knowledge.MarketWaveArticles;
import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Keeps the assistant's copy of the guides as site-service publishes and withdraws them. Other
 * site events (stores, websites) aren't the assistant's business.
 */
@Component
public class SiteEventsConsumer extends IdempotentEventHandler {

    private final KnowledgeService knowledge;

    public SiteEventsConsumer(EventHandlerSupport support, KnowledgeService knowledge) {
        super(support);
        this.knowledge = knowledge;
    }

    @KafkaListener(topics = Topics.SITE_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "assistant.guides";
    }

    @Override
    protected void apply(EventEnvelope event) {
        JsonNode p = event.payload();
        switch (event.eventType()) {
            case "GuidePublished" -> knowledge.upsert(MarketWaveArticles.guide(Json.text(p, "guideId"), Json.text(p, "slug"),
                    Json.text(p, "title"), Json.text(p, "excerpt"), Json.text(p, "body")));
            case "GuideWithdrawn" -> knowledge.remove("guide:" + Json.text(p, "guideId"));
            default -> {
            }
        }
    }
}
