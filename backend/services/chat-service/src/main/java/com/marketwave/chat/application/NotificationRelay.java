package com.marketwave.chat.application;

import com.marketwave.chat.application.realtime.Delivery;
import com.marketwave.chat.application.realtime.RealtimeEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * notification-service stores notifications; this hub is what reaches open browsers. One hub
 * instance consumes each NotificationCreated event and the realtime channel fans it out to
 * the instance that holds the user's connection.
 */
@Component
public class NotificationRelay {

    private final ApplicationEventPublisher localEvents;

    public NotificationRelay(ApplicationEventPublisher localEvents) {
        this.localEvents = localEvents;
    }

    public void relay(UUID userId, RealtimeEvent.NotificationReceived notification) {
        localEvents.publishEvent(new Delivery.Batch(List.of(new Delivery(userId, notification))));
    }
}
