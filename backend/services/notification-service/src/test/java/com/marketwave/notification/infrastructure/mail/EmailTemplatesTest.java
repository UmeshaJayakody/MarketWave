package com.marketwave.notification.infrastructure.mail;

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
