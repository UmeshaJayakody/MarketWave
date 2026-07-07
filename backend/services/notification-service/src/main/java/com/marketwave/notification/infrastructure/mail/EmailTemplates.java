package com.marketwave.notification.infrastructure.mail;

import com.marketwave.notification.application.port.EmailSender.OutgoingEmail;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

/**
 * Renders activity emails (HTML and plain text) from one layout. Every value is HTML-escaped:
 * ad titles, names and message previews are typed by other people.
 */
@Component
public class EmailTemplates {

    public record Rendered(String subject, String html, String text) {
    }

    private final String layout = load("templates/email/layout.html");

    public Rendered render(OutgoingEmail email) {
        String greeting = email.recipientName() == null || email.recipientName().isBlank()
                ? "Hi," : "Hi " + email.recipientName().strip().split("\\s+")[0] + ",";
        String body = email.body() == null ? "" : """
                <tr><td style="font-size:16px;line-height:1.6;color:#334155;padding-bottom:16px;">%s</td></tr>"""
                .formatted(escape(email.body()));
        String items = email.items().stream().map(item -> """
                        <tr><td style="padding:12px 0;border-top:1px solid #e2e8f0;">
                          <a href="%s" style="font-size:15px;font-weight:600;color:#0f172a;text-decoration:none;">%s</a>
                          <div style="font-size:13px;color:#64748b;padding-top:2px;">%s</div>
                        </td></tr>""".formatted(escape(item.url()), escape(item.headline()), escape(item.body())))
                .collect(Collectors.joining("\n"));
        String html = layout
                .replace("{{subject}}", escape(email.subject()))
                .replace("{{greeting}}", escape(greeting))
                .replace("{{headline}}", escape(email.headline()))
                .replace("{{body}}", body)
                .replace("{{items}}", items)
                .replace("{{actionText}}", escape(email.actionText()))
                .replace("{{actionUrl}}", escape(email.actionUrl()))
                .replace("{{settingsUrl}}", escape(email.settingsUrl()));
        return new Rendered(email.subject(), html, text(greeting, email));
    }

    private static String text(String greeting, OutgoingEmail email) {
        StringBuilder text = new StringBuilder(greeting).append("\n\n").append(email.headline()).append("\n");
        if (email.body() != null) {
            text.append("\n").append(email.body()).append("\n");
        }
        email.items().forEach(item -> text.append("\n- ").append(item.headline())
                .append(item.body() == null ? "" : " (" + item.body() + ")").append("\n  ").append(item.url()));
        text.append("\n\n").append(email.actionText()).append(": ").append(email.actionUrl())
                .append("\n\nChoose which emails you get: ").append(email.settingsUrl()).append("\n\nMarketWave");
        return text.toString();
    }

    private static String escape(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value, "UTF-8");
    }

    private static String load(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Missing email template " + path, e);
        }
    }
}
