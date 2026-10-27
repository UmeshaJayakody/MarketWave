package com.marketwave.notification.application;

import com.marketwave.notification.application.channel.NotificationChannel;
import com.marketwave.notification.domain.PreferenceRepository;
import com.marketwave.notification.domain.Preferences;
import com.marketwave.notification.domain.Recipient;
import com.marketwave.notification.domain.RecipientRepository;
import com.marketwave.notification.domain.WebsiteLinks;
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
    private final RecipientRepository recipients;
    private final Clock clock;

    public Notifier(List<NotificationChannel> channels, PreferenceRepository preferences, RecipientRepository recipients,
                    Clock clock) {
        this.channels = channels;
        this.preferences = preferences;
        this.recipients = recipients;
        this.clock = clock;
    }

    /** A dealer website's customer is sent to that site's pages rather than MarketWave's. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void notify(NotificationRequest news, UUID sourceEventId) {
        NotificationRequest request = recipients.findById(news.userId()).filter(Recipient::isCustomer)
                .map(customer -> news.withLink(WebsiteLinks.of(news.link())))
                .orElse(news);
        Preferences chosen = preferences.preferencesOf(request.userId());
        var now = clock.instant();
        for (NotificationChannel channel : channels) {
            if (channel.accepts(request, chosen)) {
                channel.deliver(request, sourceEventId, now);
            }
        }
    }
}
