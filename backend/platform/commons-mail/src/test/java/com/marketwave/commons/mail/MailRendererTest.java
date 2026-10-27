package com.marketwave.commons.mail;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class MailRendererTest {

    private final MailRenderer renderer = new MailRenderer("Motionstack", "https://marketwave.lk/",
            Clock.fixed(Instant.parse("2026-10-23T06:00:00Z"), ZoneOffset.UTC));

    private MailContent.Builder verification(MailBrand brand) {
        return MailContent.builder(brand, "Confirm your email address")
                .preheader("One click and your account is ready")
                .hero(MailImage.bundled("hero-account.jpg"))
                .eyebrow("Your account")
                .greeting("Hi Hiruni,")
                .paragraph("Confirm your email so buyers and sellers know you are real.")
                .fact("Email", "hiruni@example.com")
                .action("Confirm email", "https://marketwave.lk/verify-email?token=abc")
                .reason("You received this email because an account was created with this address.");
    }

    @Test
    void marketWavesEmailCarriesItsLogoPhotoAndCompany() {
        RenderedMail mail = renderer.render(verification(MailBrand.marketWave("https://marketwave.lk")).build());

        assertThat(mail.inline()).containsKeys("logo", "hero", "footer-logo");
        assertThat(mail.html())
                .contains("src=\"cid:logo\"").contains("src=\"cid:hero\"").contains("src=\"cid:footer-logo\"")
                .contains("background:#be3f0c").contains("Confirm email")
                .contains("One click and your account is ready")
                .contains("MarketWave is a product of Motionstack. © 2026 Motionstack. All rights reserved.")
                .contains("https://marketwave.lk/privacy")
                .contains("doesn&#39;t take replies")
                .contains("The MarketWave team");
        assertThat(mail.text())
                .startsWith("Hi Hiruni,\n\nConfirm your email address")
                .contains("Email: hiruni@example.com")
                .contains("Confirm email: https://marketwave.lk/verify-email?token=abc")
                .endsWith("© 2026 Motionstack");
    }

    @Test
    void aDealersEmailIsInTheirNameAndColour() {
        MailBrand dealer = MailBrand.dealer("Colombo Prestige Motors", "https://cdn.example/logo.png", "#FFD400",
                "https://colombo-prestige.marketwave.lk", null, "sales@colombo.example");

        RenderedMail mail = renderer.render(verification(dealer).build());

        assertThat(mail.inline()).containsKeys("logo", "hero").doesNotContainKey("footer-logo");
        assertThat(mail.html())
                .contains("Colombo Prestige Motors").contains("colombo-prestige.marketwave.lk")
                .contains("background:#ffd400")
                // A light colour gets dark button text, and the label stays grey to be readable.
                .contains("color:#111214;text-decoration:none;\">Confirm email")
                .contains("color:#5c5e64;\">Your account")
                .contains("Reply to this email to reach Colombo Prestige Motors.")
                .contains("Sent for Colombo Prestige Motors by MarketWave, a product of Motionstack.")
                .contains("The team at Colombo Prestige Motors")
                .doesNotContain("cid:footer-logo");
    }

    @Test
    void whatPeopleTypedCantBecomeMarkupOrFillTheLayout() {
        RenderedMail mail = renderer.render(MailContent.builder(MailBrand.marketWave("https://marketwave.lk"), "New message")
                .headline("<script>alert(1)</script> {{footer}}")
                .paragraph("Kamal & Sons \"quoted\"")
                .build());

        assertThat(mail.html()).doesNotContain("<script>").contains("&lt;script&gt;")
                .contains("Kamal &amp; Sons &quot;quoted&quot;");
        // The footer appears once: the headline's {{footer}} stayed text.
        assertThat(mail.html().split("All rights reserved").length).isEqualTo(2);
    }

    @Test
    void withoutAPhotoOrButtonThoseRowsAreLeftOut() {
        RenderedMail mail = renderer.render(MailContent.builder(MailBrand.marketWave("https://marketwave.lk"),
                "Your password was changed").paragraph("Other devices were signed out.").build());

        assertThat(mail.inline()).doesNotContainKey("hero");
        assertThat(mail.html()).doesNotContain("cid:hero").doesNotContain("If the button doesn");
    }
}
