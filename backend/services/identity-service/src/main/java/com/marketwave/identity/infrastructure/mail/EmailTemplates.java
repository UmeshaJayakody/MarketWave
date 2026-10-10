package com.marketwave.identity.infrastructure.mail;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Minimal HTML email templates with {@code {{placeholder}}} substitution. Values are
 * HTML-escaped, so a user who names themselves {@code <script>} cannot inject markup. Each
 * email goes out in a brand's name: MarketWave's, or the dealer whose website the account is on.
 */
@Component
public class EmailTemplates {

    public record Rendered(String subject, String html, String text) {
    }

    private final String layout = load("templates/email/layout.html");

    public Rendered verifyEmail(EmailBrand brand, String firstName, String link) {
        return render(brand, "Confirm your email address",
                "Hi {{name}},",
                brand.marketWave()
                        ? "Confirm your email so buyers and sellers know you are real. The link is valid for 24 hours."
                        : "Confirm your email to finish setting up your account with " + brand.name()
                                + ". The link is valid for 24 hours.",
                "Confirm email", link, Map.of("name", firstName));
    }

    public Rendered resetPassword(EmailBrand brand, String firstName, String link) {
        return render(brand, "Reset your " + brand.name() + " password",
                "Hi {{name}},",
                "We received a request to reset your password. The link is valid for 30 minutes. "
                        + "If you did not ask for this, you can ignore this email.",
                "Choose a new password", link, Map.of("name", firstName));
    }

    public Rendered passwordChanged(EmailBrand brand, String firstName, String resetLink) {
        return render(brand, "Your " + brand.name() + " password was changed",
                "Hi {{name}},",
                "Your password was just changed and other devices were signed out. "
                        + "If this was not you, reset your password now.",
                "Reset password", resetLink, Map.of("name", firstName));
    }

    private Rendered render(EmailBrand brand, String subject, String greeting, String body, String action, String link,
                            Map<String, String> values) {
        String greetingText = substitute(greeting, values, false);
        String footer = brand.marketWave()
                ? "You received this email because of activity on your MarketWave account."
                : "You received this email because of your account on " + brand.name() + "'s website.";
        String html = layout
                .replace("{{subject}}", HtmlUtils.htmlEscape(subject))
                .replace("{{brand}}", brandHtml(brand))
                .replace("{{greeting}}", substitute(greeting, values, true))
                .replace("{{body}}", HtmlUtils.htmlEscape(body))
                .replace("{{signOff}}", brand.signOff() == null ? ""
                        : "<p style=\"margin:28px 0 0;white-space:pre-line;\">" + HtmlUtils.htmlEscape(brand.signOff()) + "</p>")
                .replace("{{color}}", brand.color())
                .replace("{{buttonText}}", brand.buttonText())
                .replace("{{action}}", HtmlUtils.htmlEscape(action))
                .replace("{{link}}", HtmlUtils.htmlEscape(link))
                .replace("{{footer}}", HtmlUtils.htmlEscape(footer));
        String text = greetingText + "\n\n" + body + "\n\n" + action + ": " + link + "\n\n"
                + (brand.signOff() == null ? brand.name() : brand.signOff());
        return new Rendered(subject, html, text);
    }

    /** MarketWave's wordmark, or the dealer's logo and name. */
    private static String brandHtml(EmailBrand brand) {
        if (brand.marketWave()) {
            return "Market<span style=\"color:#ff5a1f;\">Wave</span>";
        }
        String logo = brand.logoUrl() == null ? "" : "<img src=\"" + HtmlUtils.htmlEscape(brand.logoUrl())
                + "\" alt=\"\" width=\"40\" height=\"40\" style=\"vertical-align:middle;border-radius:6px;margin-right:12px;\">";
        return logo + "<span style=\"vertical-align:middle;\">" + HtmlUtils.htmlEscape(brand.name()) + "</span>";
    }

    private static String substitute(String template, Map<String, String> values, boolean escape) {
        String result = template;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String value = entry.getValue() == null ? "" : entry.getValue();
            result = result.replace("{{" + entry.getKey() + "}}", escape ? HtmlUtils.htmlEscape(value) : value);
        }
        return result;
    }

    private static String load(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Missing email template " + path, e);
        }
    }
}
