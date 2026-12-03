package com.marketwave.assistant.infrastructure.tools;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.StringJoiner;

/** How tool results read to the model: short lines, prices and distances spelled out once. */
final class Words {

    private Words() {
    }

    static String price(BigDecimal amount, String currency) {
        if (amount == null) {
            return "price on request";
        }
        String figure = NumberFormat.getIntegerInstance(Locale.US).format(amount);
        return currency == null || "LKR".equals(currency) ? "Rs " + figure : currency + " " + figure;
    }

    static String number(Number value) {
        return NumberFormat.getIntegerInstance(Locale.US).format(value);
    }

    /** "hybrid", "plug-in hybrid": an enum value as a word. */
    static String word(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT).replace("plugin_", "plug-in ").replace('_', ' ');
    }

    /** "a, b, c", skipping the missing ones. */
    static String joined(String... parts) {
        StringJoiner joined = new StringJoiner(", ");
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                joined.add(part);
            }
        }
        return joined.toString();
    }

    /** A URL slug from a name: "Mercedes-Benz" is mercedes-benz, "G Class" is g-class. */
    static String slug(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        return name.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    /** At most {@code max} characters, cut at a word. */
    static String cut(String text, int max) {
        if (text == null || text.length() <= max) {
            return text;
        }
        int at = text.lastIndexOf(' ', max);
        return text.substring(0, at > max / 2 ? at : max) + "…";
    }
}
