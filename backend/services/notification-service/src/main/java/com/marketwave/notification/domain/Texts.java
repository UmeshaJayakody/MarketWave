package com.marketwave.notification.domain;

/** Text that comes from other services' events is cut to fit our columns rather than rejected. */
public final class Texts {

    private Texts() {
    }

    public static String fit(String text, int max) {
        if (text == null) {
            return null;
        }
        String trimmed = text.strip();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max - 1).stripTrailing() + "…";
    }
}
