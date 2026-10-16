package com.marketwave.notification.infrastructure.mail;

import com.marketwave.commons.mail.MailBrand;
import com.marketwave.commons.mail.MailContent;
import com.marketwave.commons.mail.MailImage;
import com.marketwave.commons.mail.MailRenderer;
import com.marketwave.commons.mail.RenderedMail;
import com.marketwave.notification.application.port.EmailSender.OutgoingEmail;
import com.marketwave.notification.domain.Category;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplatesTest {

    private final EmailTemplates templates = new EmailTemplates();
    private final MailRenderer renderer = new MailRenderer("Motionstack", "http://localhost:3000", Clock.systemUTC());
    private final MailBrand marketWave = MailBrand.marketWave("http://localhost:3000");

    @Test
    void escapesWhatOtherPeopleTyped() {
        RenderedMail email = renderer.render(templates.content(new OutgoingEmail("nimal@example.com", "Nimal Perera",
                "New message from <b>Kamal</b>", "Kamal sent you a message",
                "About Toyota Aqua: “<script>alert(1)</script>”", List.of(), "Reply",
                "http://localhost:3000/messages/1", "http://localhost:3000/account/notifications", marketWave,
                Category.MESSAGES, null)));

        assertThat(email.html()).contains("Hi Nimal,")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
                .doesNotContain("<script>")
                .contains("href=\"http://localhost:3000/messages/1\"")
                .contains(">Messages</p>");
        assertThat(email.text()).contains("Reply: http://localhost:3000/messages/1");
    }

    @Test
    void anEmailAboutAVehicleShowsItsPhotoAndOtherwiseTheTopicsPhoto() {
        MailContent preOrder = templates.content(new OutgoingEmail("hiruni@example.com", "Hiruni", "BYD Atto 3: At the port",
                "BYD Atto 3: At the port", "Unloading on Thursday", List.of(), "See your pre-order", "http://x/preorders/1",
                "http://x/account/notifications", marketWave, Category.RESERVATIONS, "http://media/ads/1/medium.jpg"));
        MailContent payment = templates.content(new OutgoingEmail("a@example.com", null, "Payment received", "Payment received",
                null, List.of(), "See billing", "http://x/billing", "http://x/account/notifications", marketWave,
                Category.PAYMENTS, null));

        assertThat(preOrder.hero()).isEqualTo(MailImage.remote("http://media/ads/1/medium.jpg"));
        assertThat(preOrder.eyebrow()).isEqualTo("Pre-orders");
        assertThat(payment.hero()).isEqualTo(MailImage.bundled("hero-payments.jpg"));
        assertThat(payment.greeting()).isEqualTo("Hello,");
    }

    @Test
    void digestsListEveryItem() {
        RenderedMail email = renderer.render(templates.content(new OutgoingEmail("nimal@example.com", null,
                "2 new vehicles match your saved searches", "New matches for your saved searches", null,
                List.of(new OutgoingEmail.Item("Toyota Aqua 2017 · Rs 6,750,000", "New match for “Aqua”", "http://x/ads/a"),
                        new OutgoingEmail.Item("Toyota Aqua 2015 · Rs 5,200,000", "New match for “Aqua”", "http://x/ads/b")),
                "See your saved searches", "http://x/account/searches", "http://x/account/notifications", marketWave,
                Category.SAVED_SEARCHES, null)));

        assertThat(email.html()).contains("Hello,").contains("Toyota Aqua 2017 · Rs 6,750,000").contains("http://x/ads/b");
        assertThat(email.text()).contains("- Toyota Aqua 2015 · Rs 5,200,000");
    }

    @Test
    void aDealersCustomerGetsTheEmailInTheDealersName() {
        MailBrand dealer = MailBrand.dealer("Colombo Prestige Motors", "https://cdn.example/logo.png", "#FFD400",
                "http://colombo.localhost:3000", "The Colombo team", "sales@colombo.example");

        RenderedMail email = renderer.render(templates.content(new OutgoingEmail("hiruni@example.com", "Hiruni",
                "BYD Atto 3: At the port", "BYD Atto 3: At the port", "Unloading on Thursday", List.of(),
                "See your pre-order", "http://colombo.localhost:3000/account/preorders/1",
                "http://colombo.localhost:3000/account/settings", dealer, Category.RESERVATIONS, null)));

        assertThat(email.html()).contains("Colombo Prestige Motors").contains("background:#ffd400")
                .contains("The Colombo team").contains("account on Colombo Prestige Motors&#39;s website")
                .contains("Reply to this email to reach Colombo Prestige Motors.")
                .doesNotContain("cid:footer-logo");
        assertThat(email.text()).contains("The Colombo team");
    }
}
