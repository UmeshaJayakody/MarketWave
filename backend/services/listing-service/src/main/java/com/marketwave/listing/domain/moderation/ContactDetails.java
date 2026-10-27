package com.marketwave.listing.domain.moderation;

import java.util.Locale;
import java.util.regex.Pattern;

/** Phone numbers, emails and links in free text: they belong in the contact fields, not the ad. */
public final class ContactDetails {

    private static final Pattern PHONE = Pattern.compile("(\\+?\\d[\\d\\s-]{8,}\\d)");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern LINK = Pattern.compile("(https?://|www\\.)\\S+");

    private ContactDetails() {
    }

    public static boolean present(String text) {
        if (text == null) {
            return false;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        return PHONE.matcher(lower).find() || EMAIL.matcher(lower).find() || LINK.matcher(lower).find();
    }
}
