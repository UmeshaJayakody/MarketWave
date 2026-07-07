package com.marketwave.notification.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/**
 * A new in-app notification, on {@code marketwave.notification.events} keyed by user. chat-service's
 * WebSocket hub pushes it to the person's open browsers (bell badge and toast).
 */
public record NotificationCreated(UUID notificationId, UUID userId, String category, String type, String title,
                                  String body, String link, String imageUrl, Instant createdAt) implements DomainEvent {

    @Override
    public String aggregateType() {
        return "user";
    }

    @Override
    public String aggregateId() {
        return userId.toString();
    }
}
