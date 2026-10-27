package com.marketwave.search.domain.query;

import com.marketwave.search.domain.query.QueryInterpretation.Understood;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a typed sentence ("family SUV under 8 million near Kandy") into /vehicles filters,
 * without a language model: deterministic, instant and free, and the fallback whenever the
 * model is off or failing.
 * <p>
 * Interpreter pattern: each {@link Rule} recognises one kind of phrase (a price bound, a
 * year, a mileage, a place, a known word), consumes it and records its filters. Rules run in
 * order on what earlier rules left, so "within 10 km" is a radius before anything can read it
 * as a mileage. A filter set once is not overwritten; whatever no rule consumed is returned
 * as keywords, for ranking.
 */
public final class QueryInterpreter {

    /** A place the gazetteer knows. */
    public record Place(String slug, String name) {
    }

    public static final int DEFAULT_RADIUS_KM = 25;
    public static final int LOW_MILEAGE_KM = 50_000;

    private static final String YEAR = "(19[5-9]\\d|20\\d\\d)";
    private static final String AMOUNT = "(rs\\.?\\s*|lkr\\s*)?(\\d+(?:\\.\\d+)?)\\s*"
            + "(million|mill|mil|mn|m|lakhs|lakh|lacs|lac|lks|thousand|k)?(?![a-z0-9])";
    private static final String KM = "\\s*(?:km|kms|kilometers|kilometres)";
    private static final BigDecimal MONEY_WITHOUT_UNIT = new BigDecimal("10000");

    private static final Set<String> STOPWORDS = Set.of(
            "a", "an", "the", "i", "im", "me", "my", "we", "our", "us", "want", "wanted", "wants", "need", "needs",
            "looking", "look", "for", "to", "buy", "buying", "get", "with", "and", "or", "of", "please", "car",
            "cars", "vehicle", "vehicles", "some", "any", "show", "find", "search", "in", "on", "at", "near",
            "around", "under", "over", "below", "above", "less", "more", "than", "between", "from", "price",
            "priced", "budget", "rs", "lkr", "is", "it", "that", "which", "one", "within", "up", "like", "good",
            "nice", "condition", "km", "kms");

    private final Vocabulary vocabulary;
    private final Function<String, Optional<Place>> places;
    private final List<Rule> rules = List.of(
            new Radius(), new Mileage(), new PriceBetween(), new PriceRange(), new PriceBound(), new PriceAround(),
            new YearBetween(), new YearRange(), new YearBound(), new BareYear(), new BarePrice(),
            new NamedPlace(), new KnownWords(), new BarePlace());

    /**
     * @param vocabulary the words to recognise
     * @param places     finds a place by its name, e.g. "kandy" or "nuwara eliya"
     */
    public QueryInterpreter(Vocabulary vocabulary, Function<String, Optional<Place>> places) {
        this.vocabulary = vocabulary;
        this.places = places;
    }

    public QueryInterpretation interpret(String query) {
        Parse parse = new Parse(normalise(query));
        for (Rule rule : rules) {
            rule.apply(parse);
        }
        if (parse.place != null) {
            int radius = parse.radiusKm == null ? DEFAULT_RADIUS_KM : parse.radiusKm;
            parse.at = parse.placeAt;
            parse.set(parse.placePhrase, parse.radiusKm == null ? "Near " + parse.place.name() + " (" + radius + " km)"
                    : "Within " + radius + " km of " + parse.place.name(),
                    ordered("near", parse.place.slug(), "radiusKm", String.valueOf(radius)));
        }
        List<Understood> inSentenceOrder = parse.understood.stream()
                .sorted(java.util.Comparator.comparingInt(Map.Entry::getKey)).map(Map.Entry::getValue).toList();
        Map<String, String> filters = new LinkedHashMap<>();
        inSentenceOrder.forEach(understood -> understood.keys().forEach(key -> filters.put(key, parse.filters.get(key))));
        return new QueryInterpretation(filters, inSentenceOrder, parse.keywords(), QueryInterpretation.Source.RULES);
    }

    private static final Map<String, Integer> NUMBER_WORDS = Map.ofEntries(
            Map.entry("one", 1), Map.entry("two", 2), Map.entry("three", 3), Map.entry("four", 4), Map.entry("five", 5),
            Map.entry("six", 6), Map.entry("seven", 7), Map.entry("eight", 8), Map.entry("nine", 9), Map.entry("ten", 10),
            Map.entry("eleven", 11), Map.entry("twelve", 12), Map.entry("fifteen", 15), Map.entry("twenty", 20),
            Map.entry("thirty", 30), Map.entry("forty", 40), Map.entry("fifty", 50));
    private static final Pattern SPELLED_AMOUNT = Pattern.compile("(?<![\\p{L}])(" + String.join("|", NUMBER_WORDS.keySet())
            + ")\\s+(million|lakhs?|thousand)(?![\\p{L}])");

    /**
     * Lower case, thousands separators dropped ("8,000,000"), hyphens between letters as spaces,
     * and number words before a money unit as digits ("eight million" is "8 million").
     */
    public static String normalise(String query) {
        String text = query == null ? "" : query.strip();
        text = text.replaceAll("(?<=\\d),(?=\\d{3})", "");
        text = Vocabulary.normalise(text).replaceAll("[^\\p{L}\\p{N}.+<>~' -]", " ");
        Matcher spelled = SPELLED_AMOUNT.matcher(text);
        StringBuilder digits = new StringBuilder();
        while (spelled.find()) {
            spelled.appendReplacement(digits, NUMBER_WORDS.get(spelled.group(1)) + " " + spelled.group(2));
        }
        return spelled.appendTail(digits).toString();
    }

    /** What is left of the sentence (consumed parts blanked out) and what has been understood so far. */
    static final class Parse {

        private final char[] text;
        private final Map<String, String> filters = new LinkedHashMap<>();
        /** Each understood phrase with where it starts in the sentence. */
        private final List<Map.Entry<Integer, Understood>> understood = new ArrayList<>();
        /** Where the phrase being recorded starts. */
        private int at;
        private Integer radiusKm;
        private Place place;
        private String placePhrase;
        private int placeAt;

        Parse(String text) {
            this.text = text.toCharArray();
        }

        String remaining() {
            return new String(text);
        }

        void consume(int start, int end) {
            Arrays.fill(text, start, end, ' ');
        }

        /** Records filters unless they contradict ones already set. Returns whether it did. */
        boolean set(String phrase, String label, Map<String, String> values) {
            for (Map.Entry<String, String> value : values.entrySet()) {
                String existing = filters.get(value.getKey());
                if (existing != null && !existing.equals(value.getValue())) {
                    return false;
                }
            }
            List<String> added = values.keySet().stream().filter(key -> !filters.containsKey(key)).toList();
            if (added.isEmpty()) {
                return true;
            }
            values.forEach(filters::putIfAbsent);
            understood.add(Map.entry(at, new Understood(phrase.strip(), label, added)));
            return true;
        }

        boolean has(String key) {
            return filters.containsKey(key);
        }

        String keywords() {
            List<String> words = Arrays.stream(remaining().split("\\s+"))
                    .map(word -> word.replaceAll("^[.'+~<>-]+|[.'+~<>-]+$", ""))
                    .filter(word -> !word.isBlank() && !STOPWORDS.contains(word))
                    .toList();
            return words.isEmpty() ? null : String.join(" ", words);
        }
    }

    /** Recognises one kind of phrase in what is left of the sentence. */
    interface Rule {
        void apply(Parse parse);
    }

    /** A rule driven by one regular expression: every match is offered to {@link #accept}. */
    abstract static class PatternRule implements Rule {

        private final Pattern pattern;

        PatternRule(String regex) {
            this.pattern = Pattern.compile("(?<![\\p{L}\\p{N}])" + regex);
        }

        @Override
        public void apply(Parse parse) {
            Matcher matcher = pattern.matcher(parse.remaining());
            while (matcher.find()) {
                parse.at = matcher.start();
                if (accept(parse, matcher)) {
                    parse.consume(matcher.start(), matcher.end());
                }
            }
        }

        /** Returns whether the match was understood (and is consumed). */
        abstract boolean accept(Parse parse, Matcher match);
    }

    // ---- places -------------------------------------------------------------------------

    /** "within 10 km of Kandy": the radius, and the place right after it. */
    final class Radius extends PatternRule {
        Radius() {
            super("within\\s+(\\d{1,3})" + KM + "(?:\\s+(?:of|from|around))?");
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            int km = Integer.parseInt(match.group(1));
            if (km < 1 || km > 500 || parse.radiusKm != null) {
                return false;
            }
            parse.radiusKm = km;
            placeAfter(parse, match.end());
            return true;
        }
    }

    /** "near Kandy", "in Nuwara Eliya", "around Galle". */
    final class NamedPlace extends PatternRule {
        NamedPlace() {
            super("(?:near|in|around|at|close to|nearby|from)\\s+(?=\\p{L})");
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            return parse.place == null && placeAfter(parse, match.end());
        }
    }

    /** A place named on its own ("suv kandy"), tried last on the words nothing else understood. */
    final class BarePlace implements Rule {
        @Override
        public void apply(Parse parse) {
            if (parse.place != null) {
                return;
            }
            Matcher word = Pattern.compile("\\p{L}[\\p{L}']+").matcher(parse.remaining());
            while (word.find()) {
                if (!STOPWORDS.contains(word.group()) && placeAfter(parse, word.start())) {
                    return;
                }
            }
        }
    }

    /** Tries the next three, two, then one words as a place name; consumes them if one is known. */
    private boolean placeAfter(Parse parse, int from) {
        Matcher words = Pattern.compile("\\G\\s*(\\p{L}[\\p{L}'.]*)").matcher(parse.remaining());
        List<int[]> spans = new ArrayList<>();
        int position = from;
        while (spans.size() < 3 && words.find(position)) {
            spans.add(new int[] {words.start(1), words.end(1)});
            position = words.end();
        }
        for (int count = spans.size(); count > 0; count--) {
            int end = spans.get(count - 1)[1];
            String name = parse.remaining().substring(spans.getFirst()[0], end);
            Optional<Place> found = places.apply(name);
            if (found.isPresent()) {
                parse.place = found.get();
                parse.placeAt = spans.getFirst()[0];
                parse.placePhrase = parse.remaining().substring(Math.max(0, from), end).strip();
                parse.consume(spans.getFirst()[0], end);
                return true;
            }
        }
        return false;
    }

    // ---- mileage ------------------------------------------------------------------------

    /** "under 50,000 km", "80k km", "low mileage". */
    static final class Mileage extends PatternRule {
        Mileage() {
            super("(?:(?:under|below|less than|max(?:imum)?|up to|upto|within)\\s*)?(\\d+(?:\\.\\d+)?)\\s*(k|thousand)?"
                  + "\\s*(?:km|kms|kilometers|kilometres|mileage)(?![a-z])|low\\s+(?:mileage|milage|km)");
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            if (match.group(1) == null) {
                return parse.set(match.group(), "Low mileage (under " + grouped(LOW_MILEAGE_KM) + " km)",
                        Map.of("mileageMax", String.valueOf(LOW_MILEAGE_KM)));
            }
            BigDecimal km = new BigDecimal(match.group(1)).multiply(match.group(2) == null ? BigDecimal.ONE : BigDecimal.valueOf(1000));
            long value = km.setScale(0, RoundingMode.HALF_UP).longValueExact();
            return value > 0 && parse.set(match.group(), "Under " + grouped(value) + " km",
                    Map.of("mileageMax", String.valueOf(value)));
        }
    }

    // ---- prices -------------------------------------------------------------------------

    /** An amount as typed: "8 million", "75 lakhs", "Rs 850,000", "8m". */
    record Amount(BigDecimal value, boolean money) {

        static Amount of(String currency, String number, String unit) {
            BigDecimal value = new BigDecimal(number).multiply(multiplier(unit));
            boolean money = currency != null || unit != null || value.compareTo(MONEY_WITHOUT_UNIT) >= 0;
            return new Amount(value.setScale(0, RoundingMode.HALF_UP), money);
        }

        static BigDecimal multiplier(String unit) {
            if (unit == null) {
                return BigDecimal.ONE;
            }
            return switch (unit) {
                case "million", "mill", "mil", "mn", "m" -> BigDecimal.valueOf(1_000_000);
                case "lakhs", "lakh", "lacs", "lac", "lks" -> BigDecimal.valueOf(100_000);
                default -> BigDecimal.valueOf(1_000);
            };
        }
    }

    /** "between 5 and 8 million". */
    static final class PriceBetween extends PatternRule {
        PriceBetween() {
            super("between\\s+" + AMOUNT + "\\s*and\\s*" + AMOUNT);
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            return range(parse, match);
        }
    }

    /** "5-8 million", "Rs 3 to 4 million". */
    static final class PriceRange extends PatternRule {
        PriceRange() {
            super(AMOUNT + "\\s*(?:-|to)\\s*" + AMOUNT);
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            return range(parse, match);
        }
    }

    /** Two amounts; a unit typed only on the second applies to both ("5-8 million"). */
    private static boolean range(Parse parse, Matcher match) {
        String unit = match.group(3) != null ? match.group(3) : match.group(6);
        Amount low = Amount.of(match.group(1) != null ? match.group(1) : match.group(4), match.group(2), unit);
        Amount high = Amount.of(match.group(4) != null ? match.group(4) : match.group(1), match.group(5), match.group(6));
        if (!low.money() || !high.money() || low.value().compareTo(high.value()) > 0) {
            return false;
        }
        return parse.set(match.group(), money(low.value()) + " to " + money(high.value()),
                ordered("priceMin", plain(low.value()), "priceMax", plain(high.value())));
    }

    /** "under 8 million", "max Rs 5m", "over 3 million", "budget 6.5 million". */
    static final class PriceBound extends PatternRule {
        PriceBound() {
            super("(under|below|less than|lower than|cheaper than|max(?:imum)?|up to|upto|within|not more than|no more than"
                  + "|budget(?:\\s+(?:of|is))?|<|over|above|more than|min(?:imum)?|at least|starting(?:\\s+(?:from|at))?|>)\\s*"
                  + AMOUNT);
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            Amount amount = Amount.of(match.group(2), match.group(3), match.group(4));
            if (!amount.money()) {
                return false;
            }
            boolean minimum = match.group(1).matches("over|above|more than|min.*|at least|starting.*|>");
            return minimum
                    ? parse.set(match.group(), "Over " + money(amount.value()), ordered("priceMin", plain(amount.value())))
                    : parse.set(match.group(), "Under " + money(amount.value()), Map.of("priceMax", plain(amount.value())));
        }
    }

    /** "around 8 million": within 15% either side. */
    static final class PriceAround extends PatternRule {
        PriceAround() {
            super("(?:around|about|approx(?:imately)?|roughly|~)\\s*" + AMOUNT);
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            Amount amount = Amount.of(match.group(1), match.group(2), match.group(3));
            if (!amount.money()) {
                return false;
            }
            BigDecimal low = nice(amount.value().multiply(new BigDecimal("0.85")));
            BigDecimal high = nice(amount.value().multiply(new BigDecimal("1.15")));
            return parse.set(match.group(), "Around " + money(amount.value()),
                    ordered("priceMin", plain(low), "priceMax", plain(high)));
        }
    }

    /** An amount with no bound word ("aqua 6m", "aqua 6500000") is a budget. */
    static final class BarePrice extends PatternRule {

        private static final BigDecimal PLAIN_NUMBER_BUDGET = new BigDecimal("100000");

        BarePrice() {
            super(AMOUNT);
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            Amount amount = Amount.of(match.group(1), match.group(2), match.group(3));
            boolean typedAsMoney = match.group(1) != null || match.group(3) != null
                                   || amount.value().compareTo(PLAIN_NUMBER_BUDGET) >= 0;
            if (!typedAsMoney || parse.has("priceMax")) {
                return false;
            }
            return parse.set(match.group(), "Under " + money(amount.value()), Map.of("priceMax", plain(amount.value())));
        }
    }

    // ---- years --------------------------------------------------------------------------

    /** "between 2015 and 2018". */
    static final class YearBetween extends PatternRule {
        YearBetween() {
            super("between\\s+" + YEAR + "\\s*and\\s*" + YEAR + "(?!\\d)");
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            return years(parse, match.group(), Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)));
        }
    }

    /** "2015-2018", "2015 to 2018". */
    static final class YearRange extends PatternRule {
        YearRange() {
            super(YEAR + "\\s*(?:-|to)\\s*" + YEAR + "(?!\\d)");
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            return years(parse, match.group(), Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)));
        }
    }

    /** "2018 or newer", "after 2015", "before 2010", "2012 or older". */
    static final class YearBound extends PatternRule {
        YearBound() {
            super("(nothing older than|not older than|no older than|nothing newer than|not newer than|no newer than"
                  + "|after|newer than|later than|from|since|at least|minimum|before|older than|up to|until)\\s+" + YEAR
                  + "(?!\\d)|" + YEAR + "\\s*(or newer|or later|and newer|and later|and above|or above|onwards|upwards|\\+"
                  + "|or older|or earlier|and older|or below)");
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            String word = match.group(1) != null ? match.group(1) : match.group(4);
            int year = Integer.parseInt(match.group(2) != null ? match.group(2) : match.group(3));
            return switch (word) {
                case "nothing older than", "not older than", "no older than" -> years(parse, match.group(), year, null);
                case "nothing newer than", "not newer than", "no newer than" -> years(parse, match.group(), null, year);
                case "after", "newer than", "later than" -> years(parse, match.group(), year + 1, null);
                case "before", "older than" -> years(parse, match.group(), null, year - 1);
                case "up to", "until", "or older", "or earlier", "and older", "or below" ->
                        years(parse, match.group(), null, year);
                default -> years(parse, match.group(), year, null);
            };
        }
    }

    /** A year on its own: "aqua 2017". */
    static final class BareYear extends PatternRule {
        BareYear() {
            super(YEAR + "(?![\\d.]|\\s*(?:k|m|mn|million|lakhs?|km)(?![a-z]))");
        }

        @Override
        boolean accept(Parse parse, Matcher match) {
            int year = Integer.parseInt(match.group(1));
            return !parse.has("yearMin") && !parse.has("yearMax") && years(parse, match.group(), year, year);
        }
    }

    private static boolean years(Parse parse, String phrase, Integer from, Integer to) {
        if (from != null && to != null && from > to) {
            return false;
        }
        Map<String, String> values = new LinkedHashMap<>();
        if (from != null) {
            values.put("yearMin", String.valueOf(from));
        }
        if (to != null) {
            values.put("yearMax", String.valueOf(to));
        }
        String label = from != null && from.equals(to) ? String.valueOf(from)
                : from != null && to != null ? from + " to " + to
                : from != null ? from + " or newer" : to + " or older";
        return parse.set(phrase, label, values);
    }

    // ---- words --------------------------------------------------------------------------

    /** Makes, models, body types, categories, fuels, gearboxes, conditions; longest phrase first. */
    final class KnownWords implements Rule {
        @Override
        public void apply(Parse parse) {
            List<int[]> words = new ArrayList<>();
            Matcher word = Pattern.compile("[\\p{L}\\p{N}]+(?:'[\\p{L}]+)?").matcher(parse.remaining());
            while (word.find()) {
                words.add(new int[] {word.start(), word.end()});
            }
            String text = parse.remaining();
            int i = 0;
            while (i < words.size()) {
                int taken = 0;
                for (int n = Math.min(vocabulary.longestPhrase(), words.size() - i); n > 0 && taken == 0; n--) {
                    if (!adjacent(text, words, i, n)) {
                        continue;
                    }
                    int start = words.get(i)[0];
                    int end = words.get(i + n - 1)[1];
                    String phrase = text.substring(start, end).replaceAll("\\s+", " ");
                    Optional<Vocabulary.Term> term = vocabulary.lookup(phrase);
                    parse.at = start;
                    if (term.isPresent() && parse.set(phrase, term.get().label(), term.get().filters())) {
                        parse.consume(start, end);
                        taken = n;
                    }
                }
                i += Math.max(taken, 1);
            }
        }

        /** Only words with nothing but spaces between them form a phrase. */
        private static boolean adjacent(String text, List<int[]> words, int from, int count) {
            for (int k = from; k < from + count - 1; k++) {
                if (!text.substring(words.get(k)[1], words.get(k + 1)[0]).isBlank()) {
                    return false;
                }
            }
            return true;
        }
    }

    // ---- formatting ---------------------------------------------------------------------

    /** 8000000 as "8 million", 850000 as "850,000". */
    public static String money(BigDecimal value) {
        if (value.compareTo(BigDecimal.valueOf(1_000_000)) >= 0) {
            return value.divide(BigDecimal.valueOf(1_000_000), 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
                   + " million";
        }
        return grouped(value.longValue());
    }

    public static String grouped(long value) {
        return String.format(java.util.Locale.ROOT, "%,d", value);
    }

    private static String plain(BigDecimal value) {
        return value.setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    /** A map that keeps the order its keys are given in. */
    private static Map<String, String> ordered(String... keyValues) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put(keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    /** Rounds to two significant figures, so "around 8 million" reads 6.8 to 9.2 million. */
    private static BigDecimal nice(BigDecimal value) {
        int digits = value.precision() - value.scale();
        BigDecimal step = BigDecimal.TEN.pow(Math.max(0, digits - 2));
        return value.divide(step, 0, RoundingMode.HALF_UP).multiply(step);
    }
}
