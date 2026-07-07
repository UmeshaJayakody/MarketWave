package com.marketwave.notification.application;

import com.marketwave.notification.application.channel.NotificationChannel;
import com.marketwave.notification.domain.PreferenceRepository;
import com.marketwave.notification.domain.Preferences;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Hands a notification to every channel the person wants it on (Facade over the channels).
 * Runs inside the event consumer's transaction, so the inbox entry, the notification, its
 * outbox event and any queued email commit together or not at all.
 */
@Service
public class Notifier {

    private final List<NotificationChannel> channels;
    private final PreferenceRepository preferences;
    private final Clock clock;

    public Notifier(List<NotificationChannel> channels, PreferenceRepository preferences, Clock clock) {
        this.channels = channels;
        this.preferences = preferences;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void notify(NotificationRequest request, UUID sourceEventId) {
        Preferences chosen = preferences.preferencesOf(request.userId());
        var now = clock.instant();
        for (NotificationChannel channel : channels) {
            if (channel.accepts(request, chosen)) {
                channel.deliver(request, sourceEventId, now);
            }
        }
    }
}
