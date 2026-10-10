package com.marketwave.identity.infrastructure.mail;

import java.util.regex.Pattern;

/**
 * Whose name an email goes out in: MarketWave, or the dealer whose website the account belongs to.
 *
 * @param logoUrl an http(s) image, or null
 * @param color   the button colour, a #rrggbb hex
 * @param url     the site the email's links lead back to
 * @param signOff the dealer's own closing line, or null
 * @param replyTo where replies go (the dealer's email), or null
 */
public record EmailBrand(String name, String logoUrl, String color, String url, String signOff, String replyTo,
                         boolean marketWave) {

    static final String MARKETWAVE_COLOR = "#be3f0c";
    private static final Pattern HEX = Pattern.compile("^#[0-9a-fA-F]{6}$");

    public EmailBrand {
        color = color != null && HEX.matcher(color).matches() ? color.toLowerCase() : MARKETWAVE_COLOR;
        logoUrl = logoUrl != null && logoUrl.matches("^https?://\\S+$") ? logoUrl : null;
        signOff = signOff == null || signOff.isBlank() ? null : signOff.strip();
        replyTo = replyTo == null || replyTo.isBlank() ? null : replyTo.strip();
    }

    public static EmailBrand marketWave(String url) {
        return new EmailBrand("MarketWave", null, MARKETWAVE_COLOR, url, null, null, true);
    }

    /** White or near-black, whichever reads better on the button colour. */
    public String buttonText() {
        int rgb = Integer.parseInt(color.substring(1), 16);
        double luminance = luminance((rgb >> 16) & 0xff) * 0.2126 + luminance((rgb >> 8) & 0xff) * 0.7152
                + luminance(rgb & 0xff) * 0.0722;
        double onWhite = 1.05 / (luminance + 0.05);
        double onDark = (luminance + 0.05) / 0.0586;
        return onWhite >= onDark ? "#ffffff" : "#111214";
    }

    private static double luminance(int channel) {
        double value = channel / 255.0;
        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
