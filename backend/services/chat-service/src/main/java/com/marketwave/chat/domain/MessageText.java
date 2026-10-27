package com.marketwave.chat.domain;

import com.marketwave.commons.core.error.BadRequestException;

import java.util.regex.Pattern;

/** What a message body may contain, and the one-line preview shown in inboxes. */
public final class MessageText {

    public static final int MAX_LENGTH = 2000;
    public static final int PREVIEW_LENGTH = 140;

    /** Control characters other than newline and tab (zero-width tricks, terminal escapes...). */
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n\\t]]");
    private static final Pattern BLANK_LINES = Pattern.compile("\\n{3,}");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private MessageText() {
    }

    /** Trims, drops control characters and long runs of blank lines; rejects empty or oversized text. */
    public static String normalize(String raw) {
        String text = raw == null ? "" : CONTROL.matcher(raw.replace("\r\n", "\n")).replaceAll("");
        text = BLANK_LINES.matcher(text.strip()).replaceAll("\n\n");
        if (text.isEmpty()) {
            throw new BadRequestException("EMPTY_MESSAGE", "Write a message first");
        }
        if (text.length() > MAX_LENGTH) {
            throw new BadRequestException("MESSAGE_TOO_LONG", "Messages can be up to " + MAX_LENGTH + " characters");
        }
        return text;
    }

    public static String preview(String text) {
        String line = WHITESPACE.matcher(text).replaceAll(" ").strip();
        return line.length() <= PREVIEW_LENGTH ? line : line.substring(0, PREVIEW_LENGTH - 1).stripTrailing() + "…";
    }
}
