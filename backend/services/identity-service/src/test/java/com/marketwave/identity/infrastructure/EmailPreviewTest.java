package com.marketwave.identity.infrastructure;

import com.marketwave.commons.mail.MailBrand;
import com.marketwave.commons.mail.MailContent;
import com.marketwave.commons.mail.MailRenderer;
import com.marketwave.commons.mail.MailSender;
import com.marketwave.identity.infrastructure.mail.EmailTemplates;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The account emails as people will see them, written as web pages to {@code target/mail-previews}
 * on every run (they are sent for real by the running service).
 */
class EmailPreviewTest {

    private static final String SITE = "http://localhost:3000";

    @Test
    void writesThePreviews() throws IOException {
        EmailTemplates templates = new EmailTemplates();
        MailBrand marketWave = MailBrand.marketWave(SITE);
        MailBrand dealer = MailBrand.dealer("Colombo Prestige Motors", System.getenv("MAIL_PREVIEW_LOGO"), "#be3f0c",
                "http://colombo-prestige.localhost:3000", "The team at Colombo Prestige Motors", "sales@colombo-prestige.example");
        Map<String, MailContent> samples = new LinkedHashMap<>();
        samples.put("verify-email", templates.verifyEmail(marketWave, "Umesha", "umesha@example.com", SITE + "/verify-email?token=sample"));
        samples.put("verify-email-dealer", templates.verifyEmail(dealer, "Umesha", "umesha@example.com",
                "http://colombo-prestige.localhost:3000/verify-email?token=sample"));
        samples.put("reset-password", templates.resetPassword(marketWave, "Umesha", "umesha@example.com", SITE + "/reset-password?token=sample"));
        samples.put("password-changed", templates.passwordChanged(marketWave, "Umesha", "umesha@example.com", SITE + "/forgot-password"));

        MailSender sender = new MailSender(new JavaMailSenderImpl(), new MailRenderer("Motionstack", SITE, Clock.systemUTC()),
                "MarketWave <no-reply@marketwave.local>");
        Path folder = Files.createDirectories(Path.of("target", "mail-previews"));
        for (Map.Entry<String, MailContent> sample : samples.entrySet()) {
            String html = sender.preview(sample.getValue());
            assertThat(html).doesNotContain("cid:");
            Files.writeString(folder.resolve(sample.getKey() + ".html"), html);
        }
    }
}
