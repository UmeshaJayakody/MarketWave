package com.marketwave.identity.infrastructure;

import com.marketwave.commons.mail.MailBrand;
import com.marketwave.commons.mail.MailContent;
import com.marketwave.commons.mail.MailImage;
import com.marketwave.commons.mail.MailRenderer;
import com.marketwave.commons.mail.RenderedMail;
import com.marketwave.identity.infrastructure.mail.EmailTemplates;
import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplatesTest {

    private final EmailTemplates templates = new EmailTemplates();
    private final MailRenderer renderer = new MailRenderer("Motionstack", "http://localhost:3000", Clock.systemUTC());
    private final MailBrand marketWave = MailBrand.marketWave("http://localhost:3000");

    @Test
    void theConfirmationLinkAndNameAreInBothParts() {
        MailContent email = templates.verifyEmail(marketWave, "Rajiv", "rajiv@example.com",
                "http://localhost:3000/verify-email?token=abc");
        RenderedMail rendered = renderer.render(email);

        assertThat(email.subject()).isEqualTo("Confirm your email address");
        assertThat(email.hero()).isEqualTo(MailImage.bundled("hero-account.jpg"));
        assertThat(rendered.html()).contains("Hi Rajiv,").contains("verify-email?token=abc").contains("rajiv@example.com");
        assertThat(rendered.text()).contains("Hi Rajiv,").contains("Confirm email: http://localhost:3000/verify-email?token=abc");
    }

    @Test
    void namesAndLinksAreEscaped() {
        RenderedMail rendered = renderer.render(templates.resetPassword(marketWave, "<script>alert(1)</script>",
                "a@example.com", "http://x/?a=1&b=2"));

        assertThat(rendered.html()).doesNotContain("<script>").contains("&lt;script&gt;").contains("a=1&amp;b=2");
    }

    @Test
    void aDealersCustomerGetsTheEmailInTheDealersName() {
        MailBrand dealer = MailBrand.dealer("Colombo Prestige Motors", "https://cdn.example/logo.png", "#0f766e",
                "http://colombo-prestige.localhost:3000", "The team at Colombo Prestige", "sales@colombo.example");

        MailContent email = templates.verifyEmail(dealer, "Hiruni", "hiruni@example.com",
                "http://colombo-prestige.localhost:3000/verify-email?token=abc");
        RenderedMail rendered = renderer.render(email);

        assertThat(email.subject()).isEqualTo("Confirm your email for Colombo Prestige Motors");
        assertThat(rendered.html()).contains("Thanks for joining Colombo Prestige Motors").contains("background:#0f766e")
                .contains("The team at Colombo Prestige").contains("on Colombo Prestige Motors&#39;s website");
        assertThat(templates.resetPassword(dealer, "Hiruni", "h@example.com", "http://x").subject())
                .isEqualTo("Reset your Colombo Prestige Motors password");
    }

    @Test
    void thePasswordNoticeLinksToAReset() {
        MailContent email = templates.passwordChanged(marketWave, "Rajiv", "rajiv@example.com", "http://localhost:3000/forgot-password");

        assertThat(email.subject()).isEqualTo("Your MarketWave password was changed");
        assertThat(email.action().url()).isEqualTo("http://localhost:3000/forgot-password");
        assertThat(email.hero()).isEqualTo(MailImage.bundled("hero-security.jpg"));
    }
}
