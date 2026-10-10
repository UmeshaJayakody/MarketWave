package com.marketwave.notification.infrastructure.mail;

import com.marketwave.notification.application.port.EmailSender.Brand;
import com.marketwave.notification.application.port.EmailSender.OutgoingEmail;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Renders activity emails (HTML and plain text) from one layout. Every value is HTML-escaped:
 * ad titles, names and message previews are typed by other people. A dealer website's customer
 * gets the email in the dealer's name, logo and colour.
 */
@Component
public class EmailTemplates {

    public record Rendered(String subject, String html, String text) {
    }

    private static final Pattern HEX = Pattern.compile("^#[0-9a-fA-F]{6}$");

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
        Brand brand = email.brand();
        String color = brandColor(brand);
        String footer = brand.marketWave()
                ? "You received this email because of activity on your MarketWave account."
                : "You received this email because of your account on " + brand.name() + "'s website.";
        String html = layout
                .replace("{{brand}}", brandHtml(brand))
                .replace("{{color}}", color)
                .replace("{{buttonText}}", buttonText(color))
                .replace("{{footer}}", escape(footer))
                .replace("{{signOff}}", brand.signOff() == null || brand.signOff().isBlank() ? "" : """
                        <tr><td style="font-size:15px;line-height:1.6;color:#334155;padding-top:20px;white-space:pre-line;">%s</td></tr>"""
                        .formatted(escape(brand.signOff().strip())))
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
                .append("\n\nChoose which emails you get: ").append(email.settingsUrl()).append("\n\n")
                .append(email.brand().signOff() == null || email.brand().signOff().isBlank()
                        ? email.brand().name() : email.brand().signOff().strip());
        return text.toString();
    }

    /** MarketWave's wordmark, or the dealer's logo (only an http(s) image) and name. */
    private static String brandHtml(Brand brand) {
        if (brand.marketWave()) {
            return "Market<span style=\"color:#ff5a1f;\">Wave</span>";
        }
        String logo = brand.logoUrl() == null || !brand.logoUrl().matches("^https?://\\S+$") ? ""
                : "<img src=\"" + escape(brand.logoUrl()) + "\" alt=\"\" width=\"40\" height=\"40\" "
                        + "style=\"vertical-align:middle;border-radius:6px;margin-right:12px;\">";
        return logo + "<span style=\"vertical-align:middle;\">" + escape(brand.name()) + "</span>";
    }

    /** The brand's #rrggbb colour, or MarketWave's when it isn't one. */
    private static String brandColor(Brand brand) {
        String color = brand.color();
        return color != null && HEX.matcher(color).matches() ? color.toLowerCase() : Brand.MARKETWAVE.color();
    }

    /** White or near-black, whichever reads better on the button colour. */
    static String buttonText(String color) {
        int rgb = Integer.parseInt(color.substring(1), 16);
        double luminance = channel((rgb >> 16) & 0xff) * 0.2126 + channel((rgb >> 8) & 0xff) * 0.7152
                + channel(rgb & 0xff) * 0.0722;
        return 1.05 / (luminance + 0.05) >= (luminance + 0.05) / 0.0586 ? "#ffffff" : "#111214";
    }

    private static double channel(int value) {
        double c = value / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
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
