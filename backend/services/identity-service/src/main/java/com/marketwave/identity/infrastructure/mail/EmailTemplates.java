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
 * HTML-escaped, so a user who names themselves {@code <script>} cannot inject markup.
 */
@Component
public class EmailTemplates {

    public record Rendered(String subject, String html, String text) {
    }

    private final String layout = load("templates/email/layout.html");

    public Rendered verifyEmail(String firstName, String link) {
        return render("Confirm your email address",
                "Hi {{name}},",
                "Confirm your email so buyers and sellers know you are real. The link is valid for 24 hours.",
                "Confirm email", link, Map.of("name", firstName));
    }

    public Rendered resetPassword(String firstName, String link) {
        return render("Reset your MarketWave password",
                "Hi {{name}},",
                "We received a request to reset your password. The link is valid for 30 minutes. "
                        + "If you did not ask for this, you can ignore this email.",
                "Choose a new password", link, Map.of("name", firstName));
    }

    public Rendered passwordChanged(String firstName, String resetLink) {
        return render("Your MarketWave password was changed",
                "Hi {{name}},",
                "Your password was just changed and other devices were signed out. "
                        + "If this was not you, reset your password now.",
                "Reset password", resetLink, Map.of("name", firstName));
    }

    private Rendered render(String subject, String greeting, String body, String action, String link,
                            Map<String, String> values) {
        String greetingText = substitute(greeting, values, false);
        String html = layout
                .replace("{{subject}}", HtmlUtils.htmlEscape(subject))
                .replace("{{greeting}}", substitute(greeting, values, true))
                .replace("{{body}}", HtmlUtils.htmlEscape(body))
                .replace("{{action}}", HtmlUtils.htmlEscape(action))
                .replace("{{link}}", HtmlUtils.htmlEscape(link));
        String text = greetingText + "\n\n" + body + "\n\n" + action + ": " + link + "\n\nMarketWave";
        return new Rendered(subject, html, text);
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
