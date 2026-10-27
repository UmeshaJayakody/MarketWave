package com.marketwave.notification.application.channel;

import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.notification.application.NotificationRequest;
import com.marketwave.notification.domain.Notification;
import com.marketwave.notification.domain.NotificationRepository;
import com.marketwave.notification.domain.Preferences;
import com.marketwave.notification.domain.event.NotificationCreated;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/** The bell: stores the notification, and announces it so the WebSocket hub can push it live. */
@Component
@Order(1)
public class InAppChannel implements NotificationChannel {

    private final NotificationRepository notifications;
    private final DomainEventPublisher events;

    public InAppChannel(NotificationRepository notifications, DomainEventPublisher events) {
        this.notifications = notifications;
        this.events = events;
    }

    @Override
    public boolean accepts(NotificationRequest request, Preferences preferences) {
        return request.title() != null && preferences.inApp(request.category());
    }

    @Override
    public void deliver(NotificationRequest request, UUID sourceEventId, Instant now) {
        if (notifications.existsBySourceEventIdAndUserId(sourceEventId, request.userId())) {
            return;
        }
        Notification notification = notifications.save(new Notification(request.userId(), request.category(),
                request.type(), request.title(), request.body(), request.link(), request.imageUrl(), sourceEventId));
        events.publish(Topics.NOTIFICATION_EVENTS, new NotificationCreated(notification.getId(), request.userId(),
                request.category().name(), request.type(), notification.getTitle(), notification.getBody(),
                request.link(), request.imageUrl(), now));
    }
}
