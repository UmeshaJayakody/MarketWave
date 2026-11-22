package com.marketwave.search.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.search.application.SearchViews.UnderstandView;
import com.marketwave.search.application.port.CityGazetteer;
import com.marketwave.search.application.port.QueryReader;
import com.marketwave.search.application.port.QueryReader.Reading;
import com.marketwave.search.application.port.ResultCache;
import com.marketwave.search.application.port.VocabularySource;
import com.marketwave.search.domain.SearchCriteria;
import com.marketwave.search.domain.query.Grounding;
import com.marketwave.search.domain.query.QueryInterpretation;
import com.marketwave.search.domain.query.QueryInterpretation.Understood;
import com.marketwave.search.domain.query.QueryInterpreter;
import com.marketwave.search.domain.query.QueryInterpreter.Place;
import com.marketwave.search.domain.query.Vocabulary;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Turns a typed sentence into /vehicles filters. The rule-based interpreter always runs; when
 * a language model is configured it reads the sentence too, and may add filters the rules
 * missed. It never overrides them, and what it says is used only if it names something
 * MarketWave knows (a listed make or model, a body type, a place in the gazetteer) and the
 * sentence supports it ({@link Grounding}): small models invent makes, prices and years.
 */
@Service
public class QueryUnderstanding {

    static final Duration VOCABULARY_TTL = Duration.ofMinutes(5);
    static final Duration READING_TTL = Duration.ofHours(6);
    /** Part of the cache key: bump it when the reading logic changes, so old readings are not served. */
    static final int READING_VERSION = 2;

    private static final Set<String> FUELS = Set.of("PETROL", "DIESEL", "HYBRID", "PLUGIN_HYBRID", "ELECTRIC", "CNG", "LPG");
    private static final Set<String> TRANSMISSIONS = Set.of("AUTOMATIC", "MANUAL", "TIPTRONIC", "CVT");
    private static final Set<String> CONDITIONS = Set.of("BRAND_NEW", "RECONDITIONED", "USED");
    /** Words that say "cheap to run", the one fuel a sentence may imply rather than name. */
    private static final String[] ECONOMY = {"cheap to run", "economical", "fuel efficient", "efficient", "low running cost",
            "saves fuel", "fuel saving", "good mileage"};
    /** The kinds of vehicle a sentence may imply without naming them, and the words that imply them. */
    private static final Map<Set<String>, String[]> IMPLIED_BODIES = Map.of(
            Set.of("minivan", "suv", "van"), new String[] {"family", "families", "seater", "seats", "kids", "children", "people"},
            Set.of("suv", "double-cab"), new String[] {"off road", "offroad", "rough roads", "hills", "estate roads"},
            Set.of("van", "single-cab", "double-cab", "lorries"), new String[] {"cargo", "goods", "deliveries", "business"});

    private final VocabularySource vocabularySource;
    private final CityGazetteer gazetteer;
    private final QueryReader reader;
    private final ResultCache cache;
    private final Clock clock;

    private volatile Vocabulary vocabulary;
    private volatile Instant vocabularyLoadedAt = Instant.EPOCH;

    public QueryUnderstanding(VocabularySource vocabularySource, CityGazetteer gazetteer, QueryReader reader,
                              ResultCache cache, Clock clock) {
        this.vocabularySource = vocabularySource;
        this.gazetteer = gazetteer;
        this.reader = reader;
        this.cache = cache;
        this.clock = clock;
    }

    public UnderstandView understand(String text, String country) {
        return understand(text, country, false);
    }

    /**
     * @param rulesOnly read with the rules alone, never the model: instant, for callers that
     *                  can't wait for a model (the assistant's answers without one)
     */
    public UnderstandView understand(String text, String country, boolean rulesOnly) {
        String query = text == null ? "" : text.strip();
        if (query.length() > SearchCriteria.MAX_TEXT_LENGTH) {
            throw new BadRequestException("SEARCH_TEXT_TOO_LONG", "Keep searches under " + SearchCriteria.MAX_TEXT_LENGTH + " characters");
        }
        String code = country == null || country.isBlank() ? CriteriaParser.DEFAULT_COUNTRY : country.strip().toUpperCase(Locale.ROOT);
        if (query.isEmpty()) {
            return view(new QueryInterpretation(Map.of(), List.of(), null, QueryInterpretation.Source.RULES));
        }
        if (rulesOnly) {
            return view(rules(query, code));
        }
        // Same sentence, same answer: cached, except a rules-only answer given because the model
        // failed (null is not cached), so the next asker gets the model's reading once it is back.
        String key = "understand:v" + READING_VERSION + ":" + code + ":" + QueryInterpreter.normalise(query);
        Interpreted[] fresh = new Interpreted[1];
        UnderstandView cached = cache.get(key, UnderstandView.class, READING_TTL, () -> {
            fresh[0] = interpret(query, code);
            return fresh[0].degraded() ? null : view(fresh[0].interpretation());
        });
        if (cached != null) {
            return cached;
        }
        return view((fresh[0] != null ? fresh[0] : interpret(query, code)).interpretation());
    }

    /** {@code degraded}: a model is configured but did not answer, so this is the rules' reading alone. */
    record Interpreted(QueryInterpretation interpretation, boolean degraded) {
    }

    private QueryInterpretation rules(String query, String country) {
        Function<String, Optional<Place>> places = name -> gazetteer.bySlug(country, slug(name))
                .map(city -> new Place(city.slug(), city.name()));
        return new QueryInterpreter(vocabulary(), places).interpret(query);
    }

    Interpreted interpret(String query, String country) {
        Function<String, Optional<Place>> places = name -> gazetteer.bySlug(country, slug(name))
                .map(city -> new Place(city.slug(), city.name()));
        Vocabulary words = vocabulary();
        QueryInterpretation rules = new QueryInterpreter(words, places).interpret(query);
        if (!reader.available()) {
            return new Interpreted(rules, false);
        }
        Optional<Reading> reading = reader.read(query);
        return reading.map(value -> new Interpreted(merge(query, rules, value, words, places), false))
                .orElseGet(() -> new Interpreted(rules, true));
    }

    /** Adds what the model understood and the rules did not, if it checks out. */
    QueryInterpretation merge(String query, QueryInterpretation rules, Reading reading, Vocabulary words,
                              Function<String, Optional<Place>> places) {
        Map<String, String> filters = new LinkedHashMap<>(rules.filters());
        List<Understood> understood = new ArrayList<>(rules.understood());
        int before = filters.size();
        Grounding sentence = new Grounding(query);

        // Names must be in the sentence.
        termFrom(words, reading.make(), reading.model())
                .filter(term -> term.filters().containsKey("model") ? sentence.mentions(reading.model())
                        : sentence.mentions(reading.make()))
                .ifPresent(term -> add(filters, understood, term.filters(), term.label()));
        // The kind of vehicle may be implied ("room for a big family" is a minivan), but only by
        // words that imply it, and not once a model says what it is.
        if (reading.bodyType() != null && !filters.containsKey("model")) {
            words.lookup(Vocabulary.normalise(reading.bodyType()))
                    .filter(term -> term.filters().containsKey("body") || term.filters().containsKey("category"))
                    .filter(term -> implied(term, sentence))
                    .ifPresent(term -> add(filters, understood, term.filters(), term.label()));
        }
        // A fuel must be named, except that cheap to run may be read as hybrid.
        if (reading.fuel() != null && (sentence.mentions(reading.fuel().replace('_', ' '))
                                       || ("HYBRID".equalsIgnoreCase(reading.fuel()) && sentence.mentionsAny(ECONOMY)))) {
            addEnum(filters, understood, words, "fuel", reading.fuel(), FUELS);
        }
        if (reading.transmission() != null && sentence.mentions(reading.transmission())) {
            addEnum(filters, understood, words, "transmission", reading.transmission(), TRANSMISSIONS);
        }
        if (reading.condition() != null && sentence.mentions(reading.condition().replace('_', ' '))) {
            addEnum(filters, understood, words, "condition", reading.condition(), CONDITIONS);
        }

        // Numbers must be in the sentence too (in digits or words, in any unit), and a range the
        // rules read is theirs: the model may not add the other end from the same number.
        boolean rulesReadPrice = filters.containsKey("priceMin") || filters.containsKey("priceMax");
        boolean rulesReadYear = filters.containsKey("yearMin") || filters.containsKey("yearMax");
        Long priceMin = rulesReadPrice ? null : stated(positive(reading.priceMin()), sentence);
        Long priceMax = rulesReadPrice ? null : stated(positive(reading.priceMax()), sentence);
        if (priceMin != null && priceMax != null && priceMin > priceMax) {
            priceMin = null;
        }
        if (priceMin != null) {
            add(filters, understood, Map.of("priceMin", String.valueOf(priceMin)),
                    "Over " + QueryInterpreter.money(BigDecimal.valueOf(priceMin)));
        }
        if (priceMax != null) {
            add(filters, understood, Map.of("priceMax", String.valueOf(priceMax)),
                    "Under " + QueryInterpreter.money(BigDecimal.valueOf(priceMax)));
        }
        int nextYear = clock.instant().atOffset(ZoneOffset.UTC).getYear() + 1;
        Integer yearMin = rulesReadYear ? null : year(reading.yearMin(), nextYear, sentence);
        Integer yearMax = rulesReadYear ? null : year(reading.yearMax(), nextYear, sentence);
        if (yearMin != null && yearMax != null && yearMin > yearMax) {
            yearMax = null;
        }
        if (yearMin != null) {
            add(filters, understood, Map.of("yearMin", String.valueOf(yearMin)), yearMin + " or newer");
        }
        if (yearMax != null) {
            add(filters, understood, Map.of("yearMax", String.valueOf(yearMax)), yearMax + " or older");
        }
        Long mileage = stated(positive(reading.mileageMax() == null ? null : reading.mileageMax().longValue()), sentence);
        if (mileage != null && sentence.mentionsAny("km", "kms", "kilometers", "kilometres", "mileage")) {
            add(filters, understood, Map.of("mileageMax", String.valueOf(mileage)),
                    "Under " + QueryInterpreter.grouped(mileage) + " km");
        }
        if (reading.place() != null && !filters.containsKey("near") && sentence.mentions(reading.place())) {
            places.apply(Vocabulary.normalise(reading.place())).ifPresent(place -> add(filters, understood,
                    Map.of("near", place.slug(), "radiusKm", String.valueOf(QueryInterpreter.DEFAULT_RADIUS_KM)),
                    "Near " + place.name() + " (" + QueryInterpreter.DEFAULT_RADIUS_KM + " km)"));
        }

        boolean added = filters.size() > before;
        return new QueryInterpretation(filters, understood, rules.keywords(),
                added ? QueryInterpretation.Source.AI : QueryInterpretation.Source.RULES);
    }

    /** "Toyota" + "Aqua", or the model alone, or the make alone, as the vocabulary knows them. */
    private static Optional<Vocabulary.Term> termFrom(Vocabulary words, String make, String model) {
        String brand = make == null ? "" : Vocabulary.normalise(make);
        String name = model == null ? "" : Vocabulary.normalise(model);
        if (!brand.isEmpty() && !name.isEmpty() && !name.startsWith(brand)) {
            Optional<Vocabulary.Term> both = words.lookup(brand + " " + name).filter(term -> term.filters().containsKey("model"));
            if (both.isPresent()) {
                return both;
            }
        }
        if (!name.isEmpty()) {
            Optional<Vocabulary.Term> alone = words.lookup(name).filter(term -> term.filters().containsKey("model"));
            if (alone.isPresent()) {
                return alone;
            }
        }
        return brand.isEmpty() ? Optional.empty()
                : words.lookup(brand).filter(term -> term.filters().keySet().equals(Set.of("brand")));
    }

    private static void addEnum(Map<String, String> filters, List<Understood> understood, Vocabulary words,
                                String key, String value, Set<String> allowed) {
        if (value == null) {
            return;
        }
        String name = value.strip().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (allowed.contains(name)) {
            String urlValue = Vocabulary.urlForm(name);
            String label = words.termFor(key, urlValue).map(Vocabulary.Term::label).orElse(name);
            add(filters, understood, Map.of(key, urlValue), label);
        }
    }

    /** Adds filters the rules did not set; anything that would change one of theirs is dropped. */
    private static void add(Map<String, String> filters, List<Understood> understood, Map<String, String> values, String label) {
        if (values.keySet().stream().anyMatch(filters::containsKey)) {
            return;
        }
        filters.putAll(values);
        understood.add(new Understood("", label, List.copyOf(values.keySet())));
    }

    private static Long positive(Long value) {
        return value == null || value <= 0 ? null : value;
    }

    /** The body type or category is named in the sentence, or implied by one of its words. */
    private static boolean implied(Vocabulary.Term term, Grounding sentence) {
        if (sentence.mentions(term.phrase())) {
            return true;
        }
        String value = term.filters().getOrDefault("body", term.filters().get("category"));
        return IMPLIED_BODIES.entrySet().stream()
                .anyMatch(implication -> implication.getKey().contains(value) && sentence.mentionsAny(implication.getValue()));
    }

    private static Long stated(Long value, Grounding sentence) {
        return value != null && sentence.statesAmount(value) ? value : null;
    }

    private static Integer year(Integer value, int nextYear, Grounding sentence) {
        return value == null || value < 1950 || value > nextYear || !sentence.statesYear(value) ? null : value;
    }

    private Vocabulary vocabulary() {
        Instant now = clock.instant();
        if (vocabulary == null || vocabularyLoadedAt.plus(VOCABULARY_TTL).isBefore(now)) {
            vocabulary = Vocabulary.of(vocabularySource.listedModels());
            vocabularyLoadedAt = now;
        }
        return vocabulary;
    }

    static String slug(String name) {
        return Vocabulary.normalise(name).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    /** The answer, with the /vehicles query string that applies it. */
    static UnderstandView view(QueryInterpretation interpretation) {
        Map<String, String> params = new LinkedHashMap<>(interpretation.filters());
        if (interpretation.keywords() != null) {
            params.put("q", interpretation.keywords());
            // Rank the keywords by meaning too, and drop them if nothing matches them.
            params.put("smart", "1");
        }
        String queryString = params.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        return new UnderstandView(interpretation.filters(), interpretation.understood(), interpretation.keywords(),
                interpretation.source(), queryString);
    }
}
