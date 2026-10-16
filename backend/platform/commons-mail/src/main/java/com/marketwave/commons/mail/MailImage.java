package com.marketwave.commons.mail;

/**
 * A picture in an email. Every picture travels inside the email (an inline part referenced as
 * {@code cid:}), so mail clients show it without fetching anything, and pictures from our own
 * storage show even where that storage isn't public.
 */
public sealed interface MailImage {

    /** One of the pictures bundled with this library, under {@code mail/} on the classpath. */
    record Bundled(String name) implements MailImage {
    }

    /** A picture fetched when the email is sent: an ad's photo, a dealer's logo. */
    record Remote(String url) implements MailImage {
    }

    static MailImage bundled(String name) {
        return new Bundled(name);
    }

    /** Null unless it's an http(s) address: there is no picture to send then. */
    static MailImage remote(String url) {
        return url != null && url.matches("^https?://\\S+$") ? new Remote(url) : null;
    }
}
