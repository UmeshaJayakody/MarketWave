package com.marketwave.search.domain.compare;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keeps a write-up to the facts it was given. A model writing about two vehicles likes to add
 * numbers: fuel use, service costs, resale values. None of them come from MarketWave, so a
 * number counts only if it is one of the facts (a price, a mileage, a year, an engine size, a
 * difference between them), give or take rounding ("8.5 million" for 8,450,000). Small counts
 * (seats, years apart, features) pass. List items with any other number are dropped; a summary
 * or a verdict with one sends the whole write-up back.
 */
public final class WriteUpGrounding {

    /** Counts up to this are words more than facts: "two years newer", "five seats". */
    static final int SMALL = 20;
    /** "8.5 million" for 8,450,000: rounding a model may do when it writes a figure out. */
    static final BigDecimal TOLERANCE = new BigDecimal("0.015");

    /** A number, perhaps with a word after it ("8.5 million", "12 lakhs") or k or m stuck to it ("450k"). */
    private static final Pattern NUMBER = Pattern.compile(
            "(?<![\\p{L}\\d.,])(\\d{1,3}(?:,\\d{3})+|\\d+(?:\\.\\d+)?)"
                    + "(?:\\s*(million|mn|lakhs?|lacs?|thousand)(?!\\p{L})|([km])(?![\\p{L}\\d]))?",
            Pattern.CASE_INSENSITIVE);

    private final Set<BigDecimal> facts = new HashSet<>();
    private final Set<Integer> years = new HashSet<>();

    public WriteUpGrounding(Collection<BigDecimal> facts, Collection<Integer> years) {
        facts.forEach(fact -> {
            if (fact != null) {
                this.facts.add(fact.abs());
            }
        });
        years.forEach(year -> {
            if (year != null) {
                this.years.add(year);
            }
        });
    }

    /** Grounded on every number in the brief the model was given (prices, years, the seller's own words...). */
    public static WriteUpGrounding from(String brief) {
        Set<BigDecimal> numbers = new HashSet<>();
        Set<Integer> years = new HashSet<>();
        Matcher number = NUMBER.matcher(brief);
        while (number.find()) {
            String unit = number.group(2) != null ? number.group(2) : number.group(3);
            BigDecimal value = new BigDecimal(number.group(1).replace(",", "")).multiply(unit(unit));
            numbers.add(value);
            if (unit == null && value.stripTrailingZeros().scale() <= 0 && value.intValue() >= 1950 && value.intValue() <= 2040) {
                years.add(value.intValue());
            }
        }
        return new WriteUpGrounding(numbers, years);
    }

    /** The write-up with unsupported list items left out; empty when its summary or verdict isn't supported. */
    public Optional<WriteUp> ground(WriteUp writeUp) {
        if (!supports(writeUp.summary()) || !supports(writeUp.verdictReason())) {
            return Optional.empty();
        }
        return Optional.of(writeUp.without(item -> !supports(item)));
    }

    /** Whether every number in the text is one of the facts (or a small count). */
    public boolean supports(String text) {
        if (text == null) {
            return true;
        }
        Matcher number = NUMBER.matcher(text);
        while (number.find()) {
            String unit = number.group(2) != null ? number.group(2) : number.group(3);
            BigDecimal value = new BigDecimal(number.group(1).replace(",", "")).multiply(unit(unit));
            if (!known(value, unit == null)) {
                return false;
            }
        }
        return true;
    }

    private boolean known(BigDecimal value, boolean plain) {
        if (plain && value.compareTo(BigDecimal.valueOf(SMALL)) <= 0) {
            return true;
        }
        if (plain && value.scale() <= 0 && value.compareTo(BigDecimal.valueOf(1950)) >= 0 && value.compareTo(BigDecimal.valueOf(2040)) <= 0
                && value.stripTrailingZeros().scale() <= 0) {
            return years.contains(value.intValue()) || facts.contains(value);
        }
        for (BigDecimal fact : facts) {
            if (fact.signum() == 0) {
                continue;
            }
            BigDecimal off = value.subtract(fact).abs().divide(fact, 6, RoundingMode.HALF_UP);
            if (off.compareTo(TOLERANCE) <= 0) {
                return true;
            }
        }
        return false;
    }

    private static BigDecimal unit(String word) {
        if (word == null) {
            return BigDecimal.ONE;
        }
        return switch (word.toLowerCase(Locale.ROOT)) {
            case "million", "mn", "m" -> BigDecimal.valueOf(1_000_000);
            case "lakh", "lakhs", "lac", "lacs" -> BigDecimal.valueOf(100_000);
            default -> BigDecimal.valueOf(1_000);
        };
    }
}
