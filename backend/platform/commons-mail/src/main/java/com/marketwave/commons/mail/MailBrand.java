package com.marketwave.commons.mail;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Whose name an email goes out in: MarketWave's, or the dealer whose website the account
 * belongs to.
 *
 * @param logo    the dealer's logo; MarketWave's own is bundled
 * @param color   the accent: the button, the eyebrow and the bar under the header (#rrggbb)
 * @param siteUrl the site the email's links lead back to
 * @param signOff the closing line; a default one when null
 * @param replyTo where replies go (the dealer's email), or null: nobody reads replies
 */
public record MailBrand(String name, MailImage logo, String color, String siteUrl, String signOff, String replyTo,
                        boolean marketWave) {

    /** MarketWave's orange for actions (the website's --primary). */
    public static final String MARKETWAVE_COLOR = "#be3f0c";
    private static final Pattern HEX = Pattern.compile("^#[0-9a-fA-F]{6}$");

    public MailBrand {
        color = color != null && HEX.matcher(color).matches() ? color.toLowerCase(Locale.ROOT) : MARKETWAVE_COLOR;
        signOff = blankToNull(signOff);
        replyTo = blankToNull(replyTo);
    }

    public static MailBrand marketWave(String siteUrl) {
        return new MailBrand("MarketWave", MailImage.bundled("logo.png"), MARKETWAVE_COLOR, siteUrl, null, null, true);
    }

    /** A dealer's own website: their name, logo and colour, replies to their email. */
    public static MailBrand dealer(String name, String logoUrl, String color, String siteUrl, String signOff,
                                   String replyTo) {
        return new MailBrand(name, MailImage.remote(logoUrl), color, siteUrl, signOff, replyTo, false);
    }

    /** Without the logo: it couldn't be loaded. */
    public MailBrand withoutLogo() {
        return new MailBrand(name, null, color, siteUrl, signOff, replyTo, marketWave);
    }

    /** White or near-black, whichever reads better on the accent. */
    public String textOnColor() {
        int rgb = Integer.parseInt(color.substring(1), 16);
        double luminance = channel((rgb >> 16) & 0xff) * 0.2126 + channel((rgb >> 8) & 0xff) * 0.7152
                + channel(rgb & 0xff) * 0.0722;
        return 1.05 / (luminance + 0.05) >= (luminance + 0.05) / 0.0586 ? "#ffffff" : "#111214";
    }

    /** The closing line under the message. */
    public String closing() {
        if (signOff != null) {
            return signOff;
        }
        return marketWave ? "The MarketWave team" : "The team at " + name;
    }

    private static double channel(int value) {
        double c = value / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
