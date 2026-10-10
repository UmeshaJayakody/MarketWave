package com.marketwave.notification.application.port;

import java.util.List;

/** Delivers one rendered email; throws when the mail server does not accept it. */
public interface EmailSender {

    /**
     * @param items         the lines of a digest (empty for a single email)
     * @param settingsUrl   where to change which emails you get
     */
    /** Whose name an email goes out in: MarketWave's, or the dealer whose website the customer uses. */
    record Brand(String name, String logoUrl, String color, String signOff, String replyTo, boolean marketWave) {

        public static final Brand MARKETWAVE = new Brand("MarketWave", null, "#be3f0c", null, null, true);
    }

    record OutgoingEmail(String to, String recipientName, String subject, String headline, String body,
                         List<Item> items, String actionText, String actionUrl, String settingsUrl, Brand brand) {

        /** In MarketWave's name. */
        public OutgoingEmail(String to, String recipientName, String subject, String headline, String body,
                             List<Item> items, String actionText, String actionUrl, String settingsUrl) {
            this(to, recipientName, subject, headline, body, items, actionText, actionUrl, settingsUrl, Brand.MARKETWAVE);
        }

        public record Item(String headline, String body, String url) {
        }
    }

    void send(OutgoingEmail email);
}
