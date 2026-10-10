package com.marketwave.identity.infrastructure;

import com.marketwave.identity.infrastructure.mail.EmailBrand;
import com.marketwave.identity.infrastructure.mail.EmailTemplates;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplatesTest {

    private final EmailTemplates templates = new EmailTemplates();
    private final EmailBrand marketWave = EmailBrand.marketWave("http://localhost:3000");

    @Test
    void rendersLinkAndNameInHtmlAndText() {
        EmailTemplates.Rendered email = templates.verifyEmail(marketWave, "Rajiv",
                "http://localhost:3000/verify-email?token=abc");

        assertThat(email.subject()).isEqualTo("Confirm your email address");
        assertThat(email.html()).contains("Hi Rajiv,").contains("verify-email?token=abc");
        assertThat(email.text()).contains("Hi Rajiv,").contains("Confirm email: http://localhost:3000/verify-email?token=abc");
    }

    @Test
    void escapesUserControlledValuesInHtml() {
        EmailTemplates.Rendered email = templates.resetPassword(marketWave, "<script>alert(1)</script>",
                "http://x/?a=1&b=2");

        assertThat(email.html()).doesNotContain("<script>").contains("&lt;script&gt;");
        assertThat(email.html()).contains("a=1&amp;b=2");
    }

    @Test
    void aDealersCustomerGetsTheEmailInTheDealersName() {
        EmailBrand dealer = new EmailBrand("Colombo Prestige Motors", "https://cdn.example/logo.png", "#FFD400",
                "http://colombo-prestige.localhost:3000", "The team at Colombo Prestige", "sales@colombo.example", false);

        EmailTemplates.Rendered email = templates.resetPassword(dealer, "Hiruni",
                "http://colombo-prestige.localhost:3000/reset-password?token=abc");

        assertThat(email.subject()).isEqualTo("Reset your Colombo Prestige Motors password");
        assertThat(email.html()).contains("Colombo Prestige Motors").contains("https://cdn.example/logo.png")
                .contains("background:#ffd400").contains("The team at Colombo Prestige")
                .doesNotContain("Market<span");
        // A light brand colour gets dark button text.
        assertThat(email.html()).contains("color:#111214;");
        assertThat(email.text()).endsWith("The team at Colombo Prestige");
    }

    @Test
    void aBrandNeverInjectsStyleOrScript() {
        EmailBrand dealer = new EmailBrand("<b>Evil</b>", "javascript:alert(1)", "red;background:url(x)",
                "http://evil.localhost:3000", null, null, false);

        assertThat(dealer.logoUrl()).isNull();
        assertThat(dealer.color()).isEqualTo("#be3f0c");
        assertThat(templates.verifyEmail(dealer, "A", "http://x").html()).doesNotContain("<b>Evil</b>");
    }
}
