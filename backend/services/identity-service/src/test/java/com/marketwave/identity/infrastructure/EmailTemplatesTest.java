package com.marketwave.identity.infrastructure;

import com.marketwave.identity.infrastructure.mail.EmailTemplates;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplatesTest {

    private final EmailTemplates templates = new EmailTemplates();

    @Test
    void rendersLinkAndNameInHtmlAndText() {
        EmailTemplates.Rendered email = templates.verifyEmail("Rajiv", "http://localhost:3000/verify-email?token=abc");

        assertThat(email.subject()).isEqualTo("Confirm your email address");
        assertThat(email.html()).contains("Hi Rajiv,").contains("verify-email?token=abc");
        assertThat(email.text()).contains("Hi Rajiv,").contains("Confirm email: http://localhost:3000/verify-email?token=abc");
    }

    @Test
    void escapesUserControlledValuesInHtml() {
        EmailTemplates.Rendered email = templates.resetPassword("<script>alert(1)</script>", "http://x/?a=1&b=2");

        assertThat(email.html()).doesNotContain("<script>").contains("&lt;script&gt;");
        assertThat(email.html()).contains("a=1&amp;b=2");
    }
}
