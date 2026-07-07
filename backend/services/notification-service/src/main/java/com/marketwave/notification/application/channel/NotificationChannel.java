package com.marketwave.notification.application.channel;

import com.marketwave.notification.application.NotificationRequest;
import com.marketwave.notification.domain.Preferences;

import java.time.Instant;
import java.util.UUID;

/**
 * One way of reaching people (Strategy). The notifier offers every request to every channel;
 * each decides from the request and the person's preferences whether to deliver it. A new
 * channel (push, SMS) is one more implementation, with no change to the code that raises
 * notifications.
 */
public interface NotificationChannel {

    boolean accepts(NotificationRequest request, Preferences preferences);

    /** Runs inside the transaction that consumed the triggering event. */
    void deliver(NotificationRequest request, UUID sourceEventId, Instant now);
}
