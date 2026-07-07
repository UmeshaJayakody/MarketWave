package com.marketwave.notification.application.port;

import java.util.List;

/** Delivers one rendered email; throws when the mail server does not accept it. */
public interface EmailSender {

    /**
     * @param items         the lines of a digest (empty for a single email)
     * @param settingsUrl   where to change which emails you get
     */
    record OutgoingEmail(String to, String recipientName, String subject, String headline, String body,
                         List<Item> items, String actionText, String actionUrl, String settingsUrl) {

        public record Item(String headline, String body, String url) {
        }
    }

    void send(OutgoingEmail email);
}
