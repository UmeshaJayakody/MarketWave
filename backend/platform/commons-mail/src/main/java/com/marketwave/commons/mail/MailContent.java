package com.marketwave.commons.mail;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * What one email says, in the parts the layout knows: a photo across the top, a small label, the
 * headline, a greeting, paragraphs, a few labelled facts, a list of items, one button, a note
 * under it, and why the person got it. Every text is plain; the renderer escapes it.
 *
 * @param preheader the line inboxes show after the subject
 * @param reason    the footer's "you received this because..."
 * @param settings  where to choose which emails arrive, or null for emails that always come
 */
public record MailContent(MailBrand brand, String subject, String preheader, MailImage hero, String eyebrow,
                          String headline, String greeting, List<String> paragraphs, List<Fact> facts,
                          List<Item> items, Action action, String note, String reason, String settings) {

    public record Fact(String label, String value) {
    }

    public record Item(String title, String detail, String url) {
    }

    public record Action(String text, String url) {
    }

    public MailContent {
        Objects.requireNonNull(brand, "brand");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(headline, "headline");
        paragraphs = List.copyOf(paragraphs);
        facts = List.copyOf(facts);
        items = List.copyOf(items);
    }

    public static Builder builder(MailBrand brand, String subject) {
        return new Builder(brand, subject);
    }

    /** The same email without its photo (it couldn't be loaded). */
    public MailContent withoutHero() {
        return new MailContent(brand, subject, preheader, null, eyebrow, headline, greeting, paragraphs, facts, items,
                action, note, reason, settings);
    }

    public MailContent withBrand(MailBrand other) {
        return new MailContent(other, subject, preheader, hero, eyebrow, headline, greeting, paragraphs, facts, items,
                action, note, reason, settings);
    }

    public static final class Builder {
        private final MailBrand brand;
        private final String subject;
        private String preheader;
        private MailImage hero;
        private String eyebrow;
        private String headline;
        private String greeting;
        private final List<String> paragraphs = new ArrayList<>();
        private final List<Fact> facts = new ArrayList<>();
        private final List<Item> items = new ArrayList<>();
        private Action action;
        private String note;
        private String reason;
        private String settings;

        private Builder(MailBrand brand, String subject) {
            this.brand = brand;
            this.subject = subject;
            this.headline = subject;
        }

        public Builder preheader(String preheader) { this.preheader = preheader; return this; }
        public Builder hero(MailImage hero) { this.hero = hero; return this; }
        public Builder eyebrow(String eyebrow) { this.eyebrow = eyebrow; return this; }
        public Builder headline(String headline) { this.headline = headline; return this; }
        public Builder greeting(String greeting) { this.greeting = greeting; return this; }

        public Builder paragraph(String paragraph) {
            if (paragraph != null && !paragraph.isBlank()) {
                paragraphs.add(paragraph.strip());
            }
            return this;
        }

        public Builder fact(String label, String value) {
            if (value != null && !value.isBlank()) {
                facts.add(new Fact(label, value.strip()));
            }
            return this;
        }

        public Builder item(String title, String detail, String url) { items.add(new Item(title, detail, url)); return this; }
        public Builder action(String text, String url) { this.action = text == null || url == null ? null : new Action(text, url); return this; }
        public Builder note(String note) { this.note = note; return this; }
        public Builder reason(String reason) { this.reason = reason; return this; }
        public Builder settings(String settings) { this.settings = settings; return this; }

        public MailContent build() {
            return new MailContent(brand, subject, preheader, hero, eyebrow, headline, greeting, paragraphs, facts, items,
                    action, note, reason, settings);
        }
    }
}
