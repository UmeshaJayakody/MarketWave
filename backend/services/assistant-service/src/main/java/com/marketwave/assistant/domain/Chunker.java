package com.marketwave.assistant.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cuts an article (markdown) into pieces small enough to quote and to search by meaning: one
 * per section (## or ### heading), and long sections again at paragraph breaks. Each piece
 * starts with the article's title and its section, so it still makes sense on its own.
 */
public final class Chunker {

    /** About 250 words: enough for a whole answer, small enough that a match is about one thing. */
    static final int MAX_CHARS = 1_400;

    private static final Pattern HEADING = Pattern.compile("^#{2,3}\\s+(.+?)\\s*#*\\s*$", Pattern.MULTILINE);

    private Chunker() {
    }

    public record Piece(String heading, String text) {
    }

    public static List<Piece> split(String title, String markdown) {
        List<Piece> pieces = new ArrayList<>();
        String body = markdown == null ? "" : markdown.replace("\r\n", "\n").strip();
        Matcher heading = HEADING.matcher(body);
        String current = null;
        int start = 0;
        while (heading.find()) {
            add(pieces, title, current, body.substring(start, heading.start()));
            current = heading.group(1).strip();
            start = heading.end();
        }
        add(pieces, title, current, body.substring(start));
        return pieces;
    }

    private static void add(List<Piece> pieces, String title, String heading, String section) {
        String text = section.strip();
        if (text.isEmpty()) {
            return;
        }
        String label = heading == null ? title : title + ": " + heading;
        StringBuilder piece = new StringBuilder();
        for (String paragraph : text.split("\\n\\s*\\n")) {
            String part = paragraph.strip();
            if (part.isEmpty()) {
                continue;
            }
            if (!piece.isEmpty() && piece.length() + part.length() + 2 > MAX_CHARS) {
                pieces.add(new Piece(heading, label + "\n\n" + piece));
                piece.setLength(0);
            }
            if (!piece.isEmpty()) {
                piece.append("\n\n");
            }
            piece.append(part.length() > MAX_CHARS ? part.substring(0, MAX_CHARS) : part);
        }
        if (!piece.isEmpty()) {
            pieces.add(new Piece(heading, label + "\n\n" + piece));
        }
    }
}
