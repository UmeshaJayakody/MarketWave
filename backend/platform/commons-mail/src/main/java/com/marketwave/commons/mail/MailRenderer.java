package com.marketwave.commons.mail;

import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Year;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Renders {@link MailContent} into one layout, in HTML and plain text: the brand's logo on white
 * with a bar in its colour, a photo, the message, one button, and a dark footer with who sent it
 * and why. Tables and inline styles, so it holds together in Gmail, Outlook and phone mail apps;
 * every text is escaped, since names and ad titles are typed by other people.
 */
public class MailRenderer {

    private static final String LAYOUT = load("mail/layout.html");
    private static final String MUTED = "#5c5e64";

    private final String company;
    private final String marketplaceUrl;
    private final Clock clock;

    /**
     * @param company        who runs MarketWave, for the footer ("Motionstack")
     * @param marketplaceUrl MarketWave's own address, for the footer's links
     */
    public MailRenderer(String company, String marketplaceUrl, Clock clock) {
        this.company = company;
        this.marketplaceUrl = marketplaceUrl.replaceAll("/+$", "");
        this.clock = clock;
    }

    public RenderedMail render(MailContent content) {
        MailBrand brand = content.brand();
        Map<String, MailImage> inline = new LinkedHashMap<>();
        if (brand.logo() != null) {
            inline.put("logo", brand.logo());
        }
        if (content.hero() != null) {
            inline.put("hero", content.hero());
        }
        if (brand.marketWave()) {
            inline.put("footer-logo", MailImage.bundled("logo-night.png"));
        }
        String html = LAYOUT
                .replace("{{subject}}", esc(content.subject()))
                .replace("{{preheader}}", esc(content.preheader() == null ? "" : content.preheader()))
                .replace("{{accent}}", brand.color())
                .replace("{{header}}", header(brand))
                .replace("{{hero}}", content.hero() == null ? "" : """
                        <tr><td style="padding:0;line-height:0;font-size:0;"><img src="cid:hero" width="600" alt="" style="display:block;width:100%;max-width:600px;height:auto;border:0;"></td></tr>""")
                .replace("{{eyebrow}}", content.eyebrow() == null ? "" : """
                        <p style="margin:0 0 12px;font-size:12px;font-weight:700;letter-spacing:0.14em;text-transform:uppercase;color:%s;">%s</p>"""
                        .formatted(readableAccent(brand), esc(content.eyebrow())))
                .replace("{{headline}}", esc(content.headline()))
                .replace("{{greeting}}", content.greeting() == null ? "" : """
                        <p style="margin:0 0 16px;font-size:16px;line-height:1.6;color:#111214;">%s</p>""".formatted(esc(content.greeting())))
                .replace("{{body}}", body(content))
                .replace("{{action}}", action(content, brand))
                .replace("{{note}}", note(content))
                .replace("{{closing}}", esc(brand.closing()))
                .replace("{{footer}}", footer(content, brand));
        return new RenderedMail(content.subject(), html, text(content), inline);
    }

    private static String header(MailBrand brand) {
        if (brand.marketWave()) {
            return """
                    <a href="%s" style="text-decoration:none;"><img src="cid:logo" width="174" height="31" alt="MarketWave" style="display:block;border:0;"></a>"""
                    .formatted(esc(brand.siteUrl()));
        }
        String logo = brand.logo() == null ? "" : """
                <td style="padding-right:12px;"><img src="cid:logo" width="40" height="40" alt="" style="display:block;border:0;"></td>""";
        return """
                <a href="%s" style="text-decoration:none;color:#111214;"><table role="presentation" cellpadding="0" cellspacing="0" border="0"><tr>%s<td style="font-size:19px;font-weight:800;letter-spacing:-0.01em;color:#111214;">%s</td></tr></table></a>"""
                .formatted(esc(brand.siteUrl()), logo, esc(brand.name()));
    }

    private static String body(MailContent content) {
        StringBuilder html = new StringBuilder();
        for (String paragraph : content.paragraphs()) {
            html.append("""
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.65;color:#3a3b3f;white-space:pre-line;">%s</p>"""
                    .formatted(esc(paragraph)));
        }
        if (!content.facts().isEmpty()) {
            html.append("""
                    <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="margin:8px 0 20px;border-top:1px solid #e7e7e4;">""");
            for (MailContent.Fact fact : content.facts()) {
                html.append("""
                        <tr><td style="padding:12px 12px 12px 0;border-bottom:1px solid #e7e7e4;font-size:12px;font-weight:700;letter-spacing:0.1em;text-transform:uppercase;color:%s;">%s</td><td align="right" style="padding:12px 0;border-bottom:1px solid #e7e7e4;font-size:15px;font-weight:600;color:#111214;">%s</td></tr>"""
                        .formatted(MUTED, esc(fact.label()), esc(fact.value())));
            }
            html.append("</table>");
        }
        if (!content.items().isEmpty()) {
            html.append("""
                    <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="margin:8px 0 20px;">""");
            for (MailContent.Item item : content.items()) {
                html.append("""
                        <tr><td style="padding:14px 0;border-top:1px solid #e7e7e4;"><a href="%s" style="font-size:16px;font-weight:700;color:#111214;text-decoration:none;">%s&nbsp;&rarr;</a>%s</td></tr>"""
                        .formatted(esc(item.url()), esc(item.title()), item.detail() == null ? "" : """
                                <div style="padding-top:4px;font-size:14px;line-height:1.5;color:%s;">%s</div>""".formatted(MUTED, esc(item.detail()))));
            }
            html.append("</table>");
        }
        return html.toString();
    }

    private static String action(MailContent content, MailBrand brand) {
        if (content.action() == null) {
            return "";
        }
        return """
                <tr><td class="mw-pad mw-button" style="padding:12px 40px 8px;"><table role="presentation" cellpadding="0" cellspacing="0" border="0"><tr><td style="background:%s;"><a href="%s" style="display:inline-block;padding:15px 30px;font-size:15px;font-weight:700;letter-spacing:0.01em;color:%s;text-decoration:none;">%s</a></td></tr></table></td></tr>"""
                .formatted(brand.color(), esc(content.action().url()), brand.textOnColor(), esc(content.action().text()));
    }

    private static String note(MailContent content) {
        StringBuilder html = new StringBuilder();
        if (content.note() != null) {
            html.append("""
                    <p style="margin:16px 0 0;font-size:14px;line-height:1.6;color:%s;">%s</p>""".formatted(MUTED, esc(content.note())));
        }
        if (content.action() != null) {
            html.append("""
                    <p style="margin:16px 0 0;font-size:13px;line-height:1.6;color:%s;">If the button doesn't work, copy this link into your browser:<br><a href="%s" style="color:%s;word-break:break-all;">%s</a></p>"""
                    .formatted(MUTED, esc(content.action().url()), MUTED, esc(content.action().url())));
        }
        return html.toString();
    }

    private String footer(MailContent content, MailBrand brand) {
        String link = "color:#c9c8c2;text-decoration:none;";
        String small = "margin:16px 0 0;font-size:12px;line-height:1.7;color:#9a9a94;";
        StringBuilder html = new StringBuilder();
        if (brand.marketWave()) {
            html.append("""
                    <img src="cid:footer-logo" width="174" height="31" alt="MarketWave" style="display:block;border:0;">
                    <p style="margin:16px 0 0;font-size:13px;line-height:1.6;"><a href="%1$s" style="%2$s">MarketWave</a>&nbsp;&nbsp;&middot;&nbsp;&nbsp;<a href="%1$s/contact" style="%2$s">Help</a>&nbsp;&nbsp;&middot;&nbsp;&nbsp;<a href="%1$s/privacy" style="%2$s">Privacy</a>&nbsp;&nbsp;&middot;&nbsp;&nbsp;<a href="%1$s/terms" style="%2$s">Terms</a></p>"""
                    .formatted(esc(marketplaceUrl), link));
        } else {
            html.append("""
                    <p style="margin:0;font-size:17px;font-weight:800;color:#ffffff;">%s</p>
                    <p style="margin:6px 0 0;font-size:13px;line-height:1.6;"><a href="%s" style="%s">%s</a></p>"""
                    .formatted(esc(brand.name()), esc(brand.siteUrl()), link, esc(host(brand.siteUrl()))));
        }
        if (content.reason() != null) {
            html.append("<p style=\"%s\">%s</p>".formatted(small, esc(content.reason())));
        }
        String replies = brand.replyTo() != null ? "Reply to this email to reach " + brand.name() + "."
                : "This email comes from an address that doesn't take replies.";
        html.append("<p style=\"%s\">%s".formatted(small, esc(replies)));
        if (content.settings() != null) {
            html.append(" <a href=\"%s\" style=\"color:#c9c8c2;\">Choose which emails you get</a>.".formatted(esc(content.settings())));
        }
        html.append("</p>");
        int year = Year.now(clock).getValue();
        html.append("<p style=\"%s\">%s</p>".formatted(small, esc(brand.marketWave()
                ? "MarketWave is a product of " + company + ". © " + year + " " + company + ". All rights reserved."
                : "Sent for " + brand.name() + " by MarketWave, a product of " + company + ". © " + year + " " + company + ".")));
        return html.toString();
    }

    private String text(MailContent content) {
        MailBrand brand = content.brand();
        StringBuilder text = new StringBuilder();
        if (content.greeting() != null) {
            text.append(content.greeting()).append("\n\n");
        }
        text.append(content.headline()).append("\n");
        content.paragraphs().forEach(paragraph -> text.append("\n").append(paragraph).append("\n"));
        if (!content.facts().isEmpty()) {
            text.append("\n");
            content.facts().forEach(fact -> text.append(fact.label()).append(": ").append(fact.value()).append("\n"));
        }
        content.items().forEach(item -> text.append("\n- ").append(item.title())
                .append(item.detail() == null ? "" : " (" + item.detail() + ")").append("\n  ").append(item.url()));
        if (content.action() != null) {
            text.append("\n").append(content.action().text()).append(": ").append(content.action().url()).append("\n");
        }
        if (content.note() != null) {
            text.append("\n").append(content.note()).append("\n");
        }
        text.append("\n").append(brand.closing()).append("\n\n--\n");
        if (content.reason() != null) {
            text.append(content.reason()).append("\n");
        }
        if (content.settings() != null) {
            text.append("Choose which emails you get: ").append(content.settings()).append("\n");
        }
        int year = Year.now(clock).getValue();
        text.append(brand.marketWave() ? "MarketWave, a product of " + company + ". " + marketplaceUrl
                : "Sent for " + brand.name() + " by MarketWave, a product of " + company + ". " + brand.siteUrl())
                .append("\n© ").append(year).append(" ").append(company);
        return text.toString();
    }

    /** The accent for small text on white: the brand's colour when it reads on white, else grey. */
    private static String readableAccent(MailBrand brand) {
        return "#ffffff".equals(brand.textOnColor()) ? brand.color() : MUTED;
    }

    private static String host(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? url : host;
        } catch (IllegalArgumentException e) {
            return url;
        }
    }

    static String esc(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length() + 16);
        for (char c : value.toCharArray()) {
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                // No text can complete a {{placeholder}} of the layout.
                case '{' -> out.append("&#123;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    private static String load(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Missing email layout " + path, e);
        }
    }
}
