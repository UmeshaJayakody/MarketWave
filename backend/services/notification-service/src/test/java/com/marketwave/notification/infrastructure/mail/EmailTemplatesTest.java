package com.marketwave.notification.infrastructure.mail;

import com.marketwave.notification.application.port.EmailSender.Brand;
import com.marketwave.notification.application.port.EmailSender.OutgoingEmail;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplatesTest {

    private final EmailTemplates templates = new EmailTemplates();

    @Test
    void escapesWhatOtherPeopleTyped() {
        EmailTemplates.Rendered email = templates.render(new OutgoingEmail("nimal@example.com", "Nimal Perera",
                "New message from <b>Kamal</b>", "Kamal sent you a message",
                "About Toyota Aqua: “<script>alert(1)</script>”", List.of(), "Reply",
                "http://localhost:3000/messages/1", "http://localhost:3000/account/notifications"));

        assertThat(email.html()).contains("Hi Nimal,")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
                .doesNotContain("<script>")
                .contains("href=\"http://localhost:3000/messages/1\"");
        assertThat(email.text()).contains("Reply: http://localhost:3000/messages/1");
    }

    @Test
    void aDealersCustomerGetsTheEmailInTheDealersName() {
        EmailTemplates.Rendered email = templates.render(new OutgoingEmail("hiruni@example.com", "Hiruni",
                "BYD Atto 3: At the port", "BYD Atto 3: At the port", "Unloading on Thursday", List.of(),
                "See your pre-order", "http://colombo.localhost:3000/account/preorders/1",
                "http://colombo.localhost:3000/account/settings",
                new Brand("Colombo Prestige Motors", "https://cdn.example/logo.png", "#FFD400", "The Colombo team",
                        "sales@colombo.example", false)));

        assertThat(email.html()).contains("Colombo Prestige Motors").contains("https://cdn.example/logo.png")
                .contains("background:#ffd400").contains("color:#111214;").contains("The Colombo team")
                .doesNotContain("Market<span");
        assertThat(email.text()).endsWith("The Colombo team");
    }

    @Test
    void aBrandNeverInjectsMarkup() {
        EmailTemplates.Rendered email = templates.render(new OutgoingEmail("a@example.com", null, "s", "h", null,
                List.of(), "Go", "http://x", "http://x/s",
                new Brand("<b>Evil</b>", "javascript:alert(1)", "red;x:url(y)", null, null, false)));

        assertThat(email.html()).doesNotContain("<b>Evil</b>").doesNotContain("javascript:")
                .contains("background:#be3f0c");
    }

    @Test
    void digestsListEveryItem() {
        EmailTemplates.Rendered email = templates.render(new OutgoingEmail("nimal@example.com", null,
                "2 new vehicles match your saved searches", "New matches for your saved searches", null,
                List.of(new OutgoingEmail.Item("Toyota Aqua 2017 · Rs 6,750,000", "New match for “Aqua”", "http://x/ads/a"),
                        new OutgoingEmail.Item("Toyota Aqua 2015 · Rs 5,200,000", "New match for “Aqua”", "http://x/ads/b")),
                "See your saved searches", "http://x/account/searches", "http://x/account/notifications"));

        assertThat(email.html()).contains("Hi,").contains("Toyota Aqua 2017 · Rs 6,750,000").contains("http://x/ads/b");
        assertThat(email.text()).contains("- Toyota Aqua 2015 · Rs 5,200,000");
    }
}
