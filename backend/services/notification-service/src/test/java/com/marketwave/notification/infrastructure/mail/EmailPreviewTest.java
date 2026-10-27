package com.marketwave.notification.infrastructure.mail;

import com.marketwave.commons.mail.MailBrand;
import com.marketwave.commons.mail.MailContent;
import com.marketwave.commons.mail.MailRenderer;
import com.marketwave.commons.mail.MailSender;
import com.marketwave.notification.application.port.EmailSender.OutgoingEmail;
import com.marketwave.notification.domain.Category;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The activity emails as people will see them. Each run writes them as web pages to
 * {@code target/mail-previews}. With {@code MAIL_PREVIEW_TO} (and the MAIL_* settings of a real
 * mail server, as in deploy/.env.mail) it also sends them there, to check them in a real inbox;
 * {@code MAIL_PREVIEW_IMAGE} gives the vehicle emails a real photo.
 */
class EmailPreviewTest {

    private static final String SITE = "http://localhost:3000";
    private static final String DEALER_SITE = "http://colombo-prestige.localhost:3000";

    private final EmailTemplates templates = new EmailTemplates();

    private Map<String, MailContent> samples() {
        String photo = System.getenv("MAIL_PREVIEW_IMAGE");
        MailBrand marketWave = MailBrand.marketWave(SITE);
        MailBrand dealer = MailBrand.dealer("Colombo Prestige Motors", System.getenv("MAIL_PREVIEW_LOGO"), "#be3f0c",
                DEALER_SITE, "The team at Colombo Prestige Motors", "sales@colombo-prestige.example");
        Map<String, MailContent> samples = new LinkedHashMap<>();
        samples.put("preorder-stage", templates.content(new OutgoingEmail("", "Umesha Jayakody",
                "2025 Mercedes-Benz G-Class G 63 AMG: Shipping", "Your G-Class has left Japan",
                "It sailed from Yokohama this morning and should reach Colombo port in about three weeks. We'll tell you "
                        + "the moment it lands.", List.of(), "Follow your pre-order", DEALER_SITE + "/account/preorders/1",
                DEALER_SITE + "/account/settings", dealer, Category.RESERVATIONS, photo)));
        samples.put("new-message", templates.content(new OutgoingEmail("", "Umesha Jayakody",
                "New message from Kamal Perera", "Kamal Perera sent you a message",
                "About the 2018 Toyota Aqua: “Yes, it's still available. You can see it this Saturday.”", List.of(),
                "Reply", SITE + "/messages/1", SITE + "/account/notifications", marketWave, Category.MESSAGES, null)));
        samples.put("saved-search-digest", templates.content(new OutgoingEmail("", "Umesha Jayakody",
                "3 new vehicles match your saved searches", "New matches for your saved searches", null, List.of(
                new OutgoingEmail.Item("2017 Toyota Aqua G · Rs 6,750,000", "Kandy · matches “Aqua under 7M”", SITE + "/ads/a"),
                new OutgoingEmail.Item("2019 Honda Vezel RS · Rs 9,450,000", "Colombo · matches “Hybrid SUV”", SITE + "/ads/b"),
                new OutgoingEmail.Item("2016 Suzuki Wagon R · Rs 4,200,000", "Galle · matches “City car”", SITE + "/ads/c")),
                "See your saved searches", SITE + "/account/searches", SITE + "/account/notifications", marketWave,
                Category.SAVED_SEARCHES, null)));
        samples.put("ad-live", templates.content(new OutgoingEmail("", "Umesha Jayakody",
                "Your ad is live: 2021 Ford Mustang GT", "Your ad is live",
                "“2021 Ford Mustang GT” passed review, and buyers can now find it.", List.of(), "View your ad",
                SITE + "/ads/mustang", SITE + "/account/notifications", marketWave, Category.LISTINGS, photo)));
        samples.put("payment", templates.content(new OutgoingEmail("", "Umesha Jayakody",
                "Payment received: 10 ad slots", "Thanks, your payment went through",
                "Rs 4,500 for 10 ad slots in Cars. Your waiting ad went to review.", List.of(), "See billing",
                SITE + "/billing", SITE + "/account/notifications", marketWave, Category.PAYMENTS, null)));
        return samples;
    }

    @Test
    void writesThePreviewsAndSendsThemWhenAskedTo() throws IOException {
        JavaMailSenderImpl mail = mailServer();
        MailSender sender = new MailSender(mail, new MailRenderer("Motionstack", SITE, Clock.systemUTC()),
                System.getenv().getOrDefault("MAIL_FROM", "MarketWave <no-reply@marketwave.local>"));
        Path folder = Files.createDirectories(Path.of("target", "mail-previews"));
        String to = System.getenv("MAIL_PREVIEW_TO");

        for (Map.Entry<String, MailContent> sample : samples().entrySet()) {
            String html = sender.preview(sample.getValue());
            assertThat(html).contains(sample.getValue().headline().replace("'", "&#39;")).doesNotContain("cid:");
            Files.writeString(folder.resolve(sample.getKey() + ".html"), html);
            if (to != null && !to.isBlank()) {
                sender.send(to, "Umesha Jayakody", sample.getValue());
            }
        }
    }

    /** The mail server from the MAIL_* settings, when they are set. */
    private static JavaMailSenderImpl mailServer() {
        JavaMailSenderImpl mail = new JavaMailSenderImpl();
        mail.setHost(System.getenv().getOrDefault("MAIL_HOST", "localhost"));
        mail.setPort(Integer.parseInt(System.getenv().getOrDefault("MAIL_PORT", "1025")));
        mail.setUsername(System.getenv("MAIL_USERNAME"));
        mail.setPassword(System.getenv("MAIL_PASSWORD"));
        mail.getJavaMailProperties().put("mail.smtp.auth", System.getenv().getOrDefault("MAIL_SMTP_AUTH", "false"));
        mail.getJavaMailProperties().put("mail.smtp.starttls.enable", System.getenv().getOrDefault("MAIL_STARTTLS", "false"));
        mail.getJavaMailProperties().put("mail.smtp.localhost", "marketwave.local");
        return mail;
    }
}
