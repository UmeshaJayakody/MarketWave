package com.marketwave.commons.mail;

import java.util.Map;

/**
 * An email ready to send: its HTML and plain-text parts, and the pictures the HTML shows as
 * {@code cid:<id>}, by id.
 */
public record RenderedMail(String subject, String html, String text, Map<String, MailImage> inline) {

    public RenderedMail {
        inline = Map.copyOf(inline);
    }
}
