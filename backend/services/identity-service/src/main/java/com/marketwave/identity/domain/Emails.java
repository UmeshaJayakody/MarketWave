package com.marketwave.identity.domain;

import java.util.Locale;

/**
 * Emails are compared case-insensitively ("Rajiv@Example.com" and "rajiv@example.com" are one
 * account). Normalizing on the way in keeps a plain unique index correct without citext.
 */
public final class Emails {

    private Emails() {
    }

    public static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
