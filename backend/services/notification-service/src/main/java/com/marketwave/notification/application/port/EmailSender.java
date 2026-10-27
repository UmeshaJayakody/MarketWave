package com.marketwave.notification.application.port;

import com.marketwave.commons.mail.MailBrand;
import com.marketwave.notification.domain.Category;

import java.util.List;

/** Delivers one rendered email; throws when the mail server does not accept it. */
public interface EmailSender {

    /**
     * @param items       the lines of a digest (empty for a single email)
     * @param settingsUrl where to change which emails you get
     * @param brand       whose name it goes out in: MarketWave's, or the dealer whose website the customer uses
     * @param category    what it's about, which picks its label and photo
     * @param imageUrl    the vehicle's photo, when it's about one
     */
    record OutgoingEmail(String to, String recipientName, String subject, String headline, String body,
                         List<Item> items, String actionText, String actionUrl, String settingsUrl, MailBrand brand,
                         Category category, String imageUrl) {

        public record Item(String headline, String body, String url) {
        }
    }

    void send(OutgoingEmail email);
}
