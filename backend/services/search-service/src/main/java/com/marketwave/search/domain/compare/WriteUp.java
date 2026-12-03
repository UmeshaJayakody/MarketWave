package com.marketwave.search.domain.compare;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The AI's write-up of a pair: which is the better buy and for whom, each one's strengths and
 * weak points, what to check before buying, and anything said from general knowledge of the
 * models (marked as such, not from the ads). "first" and "second" are the pair's order
 * ({@link Pair}); {@link #swapped()} turns it round for a page that shows them the other way.
 *
 * <p>Flat fields on purpose: small local models fill a flat JSON object far more reliably than
 * a nested one.
 *
 * @param verdict FIRST, SECOND, or DEPENDS when each suits different buyers
 */
public record WriteUp(String summary,
                      List<String> firstPros, List<String> firstCons, List<String> firstGoodFor, List<String> firstChecks,
                      List<String> secondPros, List<String> secondCons, List<String> secondGoodFor, List<String> secondChecks,
                      List<String> generalKnowledge, String verdict, String verdictReason) {

    static final int MAX_ITEMS = 5;
    static final int MAX_ITEM_LENGTH = 300;
    static final int MAX_SUMMARY_LENGTH = 900;
    private static final Pattern LABEL_IN_BRACKETS = Pattern.compile("\\s*\\((?:the\\s+)?(?:FIRST|SECOND)\\)");
    private static final Pattern SENTENCE_START_THE = Pattern.compile("(^|[.!?]\\s+)the ");

    public WriteUp {
        firstPros = list(firstPros);
        firstCons = list(firstCons);
        firstGoodFor = list(firstGoodFor);
        firstChecks = list(firstChecks);
        secondPros = list(secondPros);
        secondCons = list(secondCons);
        secondGoodFor = list(secondGoodFor);
        secondChecks = list(secondChecks);
        generalKnowledge = list(generalKnowledge);
    }

    /**
     * Tidied for storing: text trimmed and cut to size, empty items dropped, lists kept short, the
     * verdict one of the three. Empty when there's nothing worth showing (no summary, or nothing
     * said about either vehicle).
     */
    public Optional<WriteUp> cleaned() {
        String text = cut(summary, MAX_SUMMARY_LENGTH);
        List<String> firstGood = items(firstPros);
        List<String> secondGood = items(secondPros);
        // A small model may list one fact as both a strength and a weak point: it stays a strength.
        WriteUp tidy = new WriteUp(text, firstGood, unlike(items(firstCons), firstGood), items(firstGoodFor), items(firstChecks),
                secondGood, unlike(items(secondCons), secondGood), items(secondGoodFor), items(secondChecks), items(generalKnowledge),
                verdictOf(verdict), cut(verdictReason, MAX_ITEM_LENGTH));
        boolean saysSomething = !tidy.firstPros.isEmpty() || !tidy.firstCons.isEmpty() || !tidy.secondPros.isEmpty()
                || !tidy.secondCons.isEmpty();
        return text == null || !saysSomething ? Optional.empty() : Optional.of(tidy);
    }

    /**
     * The text with the brief's labels turned into what readers know the vehicles as: "the FIRST"
     * becomes "the 2017 Ford Mustang", and a label in brackets after a name goes. The lists keep
     * their places, so the write-up can still be turned round for a page that shows them the other way.
     */
    public WriteUp named(String first, String second) {
        UnaryOperator<String> name = text -> text == null ? null : SENTENCE_START_THE.matcher(LABEL_IN_BRACKETS.matcher(text).replaceAll("")
                .replaceAll("(?i:the\\s+)?\\bFIRST\\b", Matcher.quoteReplacement("the " + first))
                .replaceAll("(?i:the\\s+)?\\bSECOND\\b", Matcher.quoteReplacement("the " + second))).replaceAll("$1The ");
        return new WriteUp(name.apply(summary), firstPros.stream().map(name).toList(), firstCons.stream().map(name).toList(),
                firstGoodFor.stream().map(name).toList(), firstChecks.stream().map(name).toList(),
                secondPros.stream().map(name).toList(), secondCons.stream().map(name).toList(),
                secondGoodFor.stream().map(name).toList(), secondChecks.stream().map(name).toList(),
                generalKnowledge.stream().map(name).toList(), verdict, name.apply(verdictReason));
    }

    /** The same write-up with the two vehicles' places exchanged. */
    public WriteUp swapped() {
        String turned = switch (verdict == null ? "" : verdict) {
            case "FIRST" -> "SECOND";
            case "SECOND" -> "FIRST";
            default -> verdict;
        };
        return new WriteUp(summary, secondPros, secondCons, secondGoodFor, secondChecks, firstPros, firstCons, firstGoodFor,
                firstChecks, generalKnowledge, turned, verdictReason);
    }

    /** Leaves out list items {@code drop} picks; the summary and the verdict's reason stay. */
    public WriteUp without(Predicate<String> drop) {
        return new WriteUp(summary, keep(firstPros, drop), keep(firstCons, drop), keep(firstGoodFor, drop), keep(firstChecks, drop),
                keep(secondPros, drop), keep(secondCons, drop), keep(secondGoodFor, drop), keep(secondChecks, drop),
                keep(generalKnowledge, drop), verdict, verdictReason);
    }

    private static String verdictOf(String verdict) {
        String value = verdict == null ? "" : verdict.strip().toUpperCase(Locale.ROOT);
        return value.equals("FIRST") || value.equals("SECOND") ? value : "DEPENDS";
    }

    private static List<String> list(List<String> items) {
        return items == null ? List.of() : items.stream().filter(item -> item != null).toList();
    }

    private static List<String> items(List<String> items) {
        List<String> kept = new ArrayList<>();
        for (String item : items) {
            String text = cut(item, MAX_ITEM_LENGTH);
            if (text != null && kept.size() < MAX_ITEMS && kept.stream().noneMatch(text::equalsIgnoreCase)) {
                kept.add(text);
            }
        }
        return kept;
    }

    private static List<String> unlike(List<String> items, List<String> others) {
        return items.stream().filter(item -> others.stream().noneMatch(other -> other.equalsIgnoreCase(item))).toList();
    }

    private static List<String> keep(List<String> items, Predicate<String> drop) {
        return items.stream().filter(drop.negate()).toList();
    }

    private static String cut(String text, int max) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String value = text.strip().replaceAll("\\s+", " ");
        return value.length() <= max ? value : value.substring(0, max - 1).strip() + "…";
    }
}
