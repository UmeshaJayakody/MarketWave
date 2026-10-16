package com.marketwave.notification.application.channel;

import com.marketwave.notification.application.NotificationProperties;
import com.marketwave.notification.application.NotificationRequest;
import com.marketwave.notification.application.NotificationRequest.EmailRequest;
import com.marketwave.notification.domain.Preferences;
import com.marketwave.notification.domain.QueuedEmail;
import com.marketwave.notification.domain.QueuedEmailRepository;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * Email, queued rather than sent: the row is written in the same transaction as everything
 * else, and {@link com.marketwave.notification.application.EmailDispatcher} sends it later.
 * Whether the person can be emailed (confirmed address, active account) is checked when it is
 * sent, against the latest identity events.
 */
@Component
@Order(2)
public class EmailChannel implements NotificationChannel {

    private final QueuedEmailRepository queue;
    private final NotificationProperties properties;

    public EmailChannel(QueuedEmailRepository queue, NotificationProperties properties) {
        this.queue = queue;
        this.properties = properties;
    }

    @Override
    public boolean accepts(NotificationRequest request, Preferences preferences) {
        return request.email() != null && preferences.email(request.category());
    }

    @Override
    public void deliver(NotificationRequest request, UUID sourceEventId, Instant now) {
        EmailRequest email = request.email();
        if (email.throttleKey() != null && queue.existsByUserIdAndThrottleKeyAndCreatedAtAfter(
                request.userId(), email.throttleKey(), now.minus(email.throttleWindow()))) {
            return;
        }
        Instant sendAfter = email.delivery() == QueuedEmail.Delivery.DIGEST ? now.plus(properties.digestDelay()) : now;
        queue.save(new QueuedEmail(request.userId(), request.category(), email.delivery(), email.subject(),
                email.headline(), email.body(), request.link(), email.actionText(), request.imageUrl(), email.throttleKey(),
                sendAfter));
    }
}
