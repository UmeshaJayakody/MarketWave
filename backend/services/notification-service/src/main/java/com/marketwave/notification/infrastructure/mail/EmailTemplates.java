package com.marketwave.notification.infrastructure.mail;

import com.marketwave.commons.mail.MailContent;
import com.marketwave.commons.mail.MailImage;
import com.marketwave.notification.application.port.EmailSender.OutgoingEmail;
import com.marketwave.notification.domain.Category;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Activity emails in commons-mail's layout: a label and a photo for what each is about (the
 * vehicle's own photo when there is one), the headline, the person's name, and one button.
 */
@Component
public class EmailTemplates {

    private record Look(String label, String photo) {
    }

    private static final Map<Category, Look> LOOKS = Map.ofEntries(
            Map.entry(Category.ACCOUNT, new Look("Your account", "hero-account.jpg")),
            Map.entry(Category.LISTINGS, new Look("Your ads", "hero-vehicles.jpg")),
            Map.entry(Category.SAVED_SEARCHES, new Look("Saved searches", "hero-vehicles.jpg")),
            Map.entry(Category.MESSAGES, new Look("Messages", "hero-messages.jpg")),
            Map.entry(Category.PAYMENTS, new Look("Payments", "hero-payments.jpg")),
            Map.entry(Category.AUCTIONS, new Look("Auctions", "hero-auctions.jpg")),
            Map.entry(Category.RESERVATIONS, new Look("Pre-orders", "hero-preorders.jpg")),
            Map.entry(Category.WANTED, new Look("Wanted requests", "hero-vehicles.jpg")),
            Map.entry(Category.STATIONS, new Look("Stations", "hero-stations.jpg")),
            Map.entry(Category.RENTALS, new Look("Rentals", "hero-vehicles.jpg")),
            Map.entry(Category.TRIPS, new Look("Trips", "hero-trips.jpg")));

    public MailContent content(OutgoingEmail email) {
        Look look = LOOKS.getOrDefault(email.category(), LOOKS.get(Category.ACCOUNT));
        MailImage photo = MailImage.remote(email.imageUrl());
        MailContent.Builder content = MailContent.builder(email.brand(), email.subject())
                .preheader(email.body() != null ? email.body() : email.headline())
                .hero(photo != null ? photo : MailImage.bundled(look.photo()))
                .eyebrow(look.label())
                .headline(email.headline())
                .greeting(greeting(email.recipientName()))
                .paragraph(email.body())
                .action(email.actionText(), email.actionUrl())
                .reason(email.brand().marketWave()
                        ? "You received this email because of activity on your MarketWave account."
                        : "You received this email because of your account on " + email.brand().name() + "'s website.")
                .settings(email.settingsUrl());
        email.items().forEach(item -> content.item(item.headline(), item.body(), item.url()));
        return content.build();
    }

    private static String greeting(String name) {
        return name == null || name.isBlank() ? "Hello," : "Hi " + name.strip().split("\\s+")[0] + ",";
    }
}
