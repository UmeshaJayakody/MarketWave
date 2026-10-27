package com.marketwave.notification.application;

import com.marketwave.notification.domain.Category;
import com.marketwave.notification.domain.QueuedEmail;

import java.time.Duration;
import java.util.UUID;

/**
 * Something to tell one person, before preferences decide how. {@code email} is null when the
 * news never warrants an email.
 *
 * @param link a path in the web app, e.g. {@code /ads/toyota-aqua-2017-3f9c1a}
 */
public record NotificationRequest(UUID userId, Category category, String type, String title, String body, String link,
                                  String imageUrl, EmailRequest email) {

    /**
     * @param throttleKey    with {@code throttleWindow}: skip this email if one with the same key
     *                       went to the same person within the window
     */
    public record EmailRequest(QueuedEmail.Delivery delivery, String subject, String headline, String body,
                               String actionText, String throttleKey, Duration throttleWindow) {

        public static EmailRequest immediate(String subject, String headline, String body, String actionText) {
            return new EmailRequest(QueuedEmail.Delivery.IMMEDIATE, subject, headline, body, actionText, null, null);
        }

        public static EmailRequest digest(String headline, String body) {
            return new EmailRequest(QueuedEmail.Delivery.DIGEST, headline, headline, body, null, null, null);
        }

        public EmailRequest throttled(String key, Duration window) {
            return new EmailRequest(delivery, subject, headline, body, actionText, key, window);
        }
    }

    /** Without an email; add one with {@link #withEmail}. */
    public static NotificationRequest of(UUID userId, Category category, String type, String title, String body,
                                         String link, String imageUrl) {
        return new NotificationRequest(userId, category, type, title, body, link, imageUrl, null);
    }

    public NotificationRequest withEmail(EmailRequest email) {
        return new NotificationRequest(userId, category, type, title, body, link, imageUrl, email);
    }

    public NotificationRequest withLink(String link) {
        return new NotificationRequest(userId, category, type, title, body, link, imageUrl, email);
    }
}
