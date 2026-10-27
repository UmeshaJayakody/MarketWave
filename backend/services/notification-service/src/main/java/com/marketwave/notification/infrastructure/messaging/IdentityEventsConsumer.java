package com.marketwave.notification.infrastructure.messaging;

import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import com.marketwave.notification.application.ActivityNotifications;
import com.marketwave.notification.application.RecipientDirectory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

import static com.marketwave.notification.infrastructure.messaging.Payloads.bool;
import static com.marketwave.notification.infrastructure.messaging.Payloads.text;
import static com.marketwave.notification.infrastructure.messaging.Payloads.uuid;

/** Who people are and whether we may email them; a welcome for new accounts. */
@Component
public class IdentityEventsConsumer extends IdempotentEventHandler {

    private final RecipientDirectory recipients;
    private final ActivityNotifications notifications;
    private final Freshness freshness;

    public IdentityEventsConsumer(EventHandlerSupport support, RecipientDirectory recipients,
                                  ActivityNotifications notifications, Freshness freshness) {
        super(support);
        this.recipients = recipients;
        this.notifications = notifications;
        this.freshness = freshness;
    }

    @KafkaListener(topics = Topics.IDENTITY_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "notification.identity-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        JsonNode payload = event.payload();
        UUID userId = uuid(payload, "userId");
        switch (event.eventType()) {
            case "UserRegistered" -> {
                String site = text(payload, "siteHandle");
                recipients.registered(userId, text(payload, "email"), text(payload, "displayName"),
                        bool(payload, "emailVerified"), uuid(payload, "siteId"), site);
                if (freshness.isNews(event)) {
                    if (site == null) {
                        notifications.welcome(userId, text(payload, "displayName"), event.eventId());
                    } else {
                        notifications.welcomeCustomer(userId, text(payload, "displayName"), event.eventId());
                    }
                }
            }
            case "UserEmailVerified" -> recipients.emailVerified(userId, text(payload, "email"));
            case "UserProfileUpdated" -> recipients.renamed(userId, text(payload, "displayName"));
            case "UserSuspended" -> recipients.suspended(userId, true);
            case "UserReactivated" -> recipients.suspended(userId, false);
            default -> {
                // Role changes do not concern notifications.
            }
        }
    }
}
