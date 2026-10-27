package com.marketwave.search.domain.query;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks a language model's reading against the sentence it read. Small models are fluent
 * and confident and invent details: asked about "room for my big family", one answered with
 * a make, a price range, years and a mileage. So names and numbers count only if the
 * sentence contains them; only kinds of vehicle may be implied ("big family" is a minivan).
 */
public final class Grounding {

    private static final Map<String, Integer> NUMBER_WORDS = Map.ofEntries(
            Map.entry("one", 1), Map.entry("two", 2), Map.entry("three", 3), Map.entry("four", 4), Map.entry("five", 5),
            Map.entry("six", 6), Map.entry("seven", 7), Map.entry("eight", 8), Map.entry("nine", 9), Map.entry("ten", 10),
            Map.entry("eleven", 11), Map.entry("twelve", 12), Map.entry("fifteen", 15), Map.entry("twenty", 20),
            Map.entry("thirty", 30), Map.entry("forty", 40), Map.entry("fifty", 50));
    private final String text;
    private final Set<BigDecimal> numbers = new HashSet<>();
    /** The units amounts are written in here: plain, and any of thousands, lakhs, millions the sentence uses. */
    private final Set<Long> units = new HashSet<>(Set.of(1L));

    public Grounding(String sentence) {
        this.text = QueryInterpreter.normalise(sentence);
        Matcher number = Pattern.compile("(?<![\\p{L}\\p{N}.])\\d+(?:\\.\\d+)?").matcher(text);
        while (number.find()) {
            numbers.add(new BigDecimal(number.group()).stripTrailingZeros());
        }
        NUMBER_WORDS.forEach((word, value) -> {
            if (mentions(word)) {
                numbers.add(BigDecimal.valueOf(value));
            }
        });
        if (Pattern.compile("\\d\\s*(k|thousand)(?![a-z])|(?<![a-z])thousand(?![a-z])").matcher(text).find()) {
            units.add(1_000L);
        }
        if (Pattern.compile("(?<![a-z])(lakhs?|lacs?|lks)(?![a-z])").matcher(text).find()) {
            units.add(100_000L);
        }
        if (Pattern.compile("\\d\\s*(m|mn)(?![a-z])|(?<![a-z])(million|mill|mil)(?![a-z])").matcher(text).find()) {
            units.add(1_000_000L);
        }
    }

    /** Whether the sentence contains this word or phrase (whole words, any case). */
    public boolean mentions(String phrase) {
        if (phrase == null || phrase.isBlank()) {
            return false;
        }
        String wanted = Vocabulary.normalise(phrase);
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(wanted) + "(?![\\p{L}\\p{N}])").matcher(text).find();
    }

    public boolean mentionsAny(String... phrases) {
        for (String phrase : phrases) {
            if (mentions(phrase)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the sentence states this amount in a unit it uses ("8 million" and "eight million"
     * state 8000000; "80 lakhs" states 8000000; "8 million" does not state 800000).
     */
    public boolean statesAmount(long value) {
        for (long unit : units) {
            BigDecimal inUnits = BigDecimal.valueOf(value).divide(BigDecimal.valueOf(unit));
            if (numbers.contains(inUnits.stripTrailingZeros())) {
                return true;
            }
        }
        return false;
    }

    /** Whether the sentence names this year, or the one either side ("after 2015" is 2016 or newer). */
    public boolean statesYear(int year) {
        return numbers.contains(BigDecimal.valueOf(year)) || numbers.contains(BigDecimal.valueOf(year - 1))
               || numbers.contains(BigDecimal.valueOf(year + 1));
    }
}
