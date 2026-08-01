package com.marketwave.search.domain.query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The words the query interpreter recognises, each standing for one or more filters: fixed
 * words for fuel, gearbox, condition, body types and categories, plus the makes and models
 * that are listed right now. Phrases are stored normalised the way {@link QueryInterpreter}
 * normalises queries (lower case, hyphens between letters as spaces).
 */
public final class Vocabulary {

    /** A phrase and the /vehicles filters it means, e.g. "suv" means body=suv. */
    public record Term(String phrase, Map<String, String> filters, String label) {
    }

    /** One listed model, with its make. */
    public record MakeModel(String brandSlug, String brandName, String modelSlug, String modelName) {
    }

    private final Map<String, Term> terms;
    private final int longestPhrase;

    private Vocabulary(Map<String, Term> terms) {
        this.terms = Map.copyOf(terms);
        this.longestPhrase = terms.keySet().stream().mapToInt(phrase -> phrase.split(" ").length).max().orElse(1);
    }

    public static Vocabulary of(List<MakeModel> listed) {
        Map<String, Term> terms = new HashMap<>();
        fixed(terms);
        Map<String, List<MakeModel>> byModelName = new HashMap<>();
        for (MakeModel model : listed) {
            String brand = normalise(model.brandName());
            String name = normalise(model.modelName());
            put(terms, brand, model.brandName(), "brand", model.brandSlug());
            put(terms, brand + " " + name, model.brandName() + " " + model.modelName(),
                    "brand", model.brandSlug(), "model", model.modelSlug());
            byModelName.computeIfAbsent(name, key -> new ArrayList<>()).add(model);
        }
        // A model name alone ("aqua") also means its make, unless two makes use the name.
        byModelName.forEach((name, models) -> {
            if (models.size() == 1 && !terms.containsKey(name)) {
                MakeModel model = models.getFirst();
                put(terms, name, model.brandName() + " " + model.modelName(),
                        "brand", model.brandSlug(), "model", model.modelSlug());
            }
        });
        return new Vocabulary(terms);
    }

    public Optional<Term> lookup(String phrase) {
        Term term = terms.get(phrase);
        if (term == null && phrase.length() > 3 && phrase.endsWith("s")) {
            term = terms.get(phrase.substring(0, phrase.length() - 1));    // "suvs", "vans", "hybrids"
        }
        return Optional.ofNullable(term);
    }

    /** The term that sets exactly this filter (fuel=HYBRID is "Hybrid"), for labelling. */
    public Optional<Term> termFor(String key, String value) {
        return terms.values().stream()
                .filter(term -> term.filters().size() == 1 && value.equals(term.filters().get(key)))
                .findFirst();
    }

    public int longestPhrase() {
        return longestPhrase;
    }

    /** Lower case, accents kept, hyphens between letters as spaces ("X-Trail" is "x trail"). */
    public static String normalise(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("(?<=\\p{L})-(?=\\p{L})", " ").replaceAll("\\s+", " ").strip();
    }

    private static void fixed(Map<String, Term> terms) {
        body(terms, "Sedan", "sedan", "sedan", "saloon");
        body(terms, "Hatchback", "hatchback", "hatchback", "hatch");
        body(terms, "Station wagon", "station-wagon", "station wagon", "wagon", "estate");
        body(terms, "Coupe", "coupe", "coupe");
        body(terms, "Convertible", "convertible", "convertible", "cabriolet", "cabrio");
        body(terms, "SUV", "suv", "suv", "4x4");
        body(terms, "Crossover", "crossover", "crossover");
        body(terms, "Van", "van", "van");
        body(terms, "Minivan / MPV", "minivan", "minivan", "mpv", "people carrier");
        body(terms, "Double cab", "double-cab", "double cab", "crew cab");
        body(terms, "Single cab", "single-cab", "single cab");
        body(terms, "Scooter", "scooter", "scooter", "scooty");
        body(terms, "Sport bike", "sport-bike", "sport bike", "sports bike");

        category(terms, "SUVs & Jeeps", "suvs", "jeep");
        category(terms, "Cabs & pickups", "pickups", "pickup", "pick up", "cab");
        category(terms, "Motorcycles", "motorcycles", "motorcycle", "motorbike", "motor bike", "bike");
        category(terms, "Three-wheelers", "three-wheelers", "three wheeler", "3 wheeler", "tuk tuk", "tuk", "trishaw");
        category(terms, "Lorries & trucks", "lorries", "lorry", "truck", "tipper");
        category(terms, "Buses", "buses", "bus");

        enumTerm(terms, "fuel", "PETROL", "Petrol", "petrol", "gasoline");
        enumTerm(terms, "fuel", "DIESEL", "Diesel", "diesel");
        enumTerm(terms, "fuel", "HYBRID", "Hybrid", "hybrid");
        enumTerm(terms, "fuel", "PLUGIN_HYBRID", "Plug-in hybrid", "plug in hybrid", "plugin hybrid", "phev");
        enumTerm(terms, "fuel", "ELECTRIC", "Electric", "electric", "ev", "bev");
        enumTerm(terms, "fuel", "CNG", "CNG", "cng");
        enumTerm(terms, "fuel", "LPG", "LPG", "lpg");
        enumTerm(terms, "transmission", "AUTOMATIC", "Automatic", "automatic", "auto");
        enumTerm(terms, "transmission", "MANUAL", "Manual", "manual", "stick shift");
        enumTerm(terms, "transmission", "TIPTRONIC", "Tiptronic", "tiptronic");
        enumTerm(terms, "transmission", "CVT", "CVT", "cvt");
        enumTerm(terms, "condition", "BRAND_NEW", "Brand new", "brand new", "new");
        enumTerm(terms, "condition", "RECONDITIONED", "Reconditioned", "reconditioned", "recondition", "recon",
                "unregistered");
        enumTerm(terms, "condition", "USED", "Used", "used", "second hand", "pre owned");
    }

    private static void body(Map<String, Term> terms, String label, String slug, String... phrases) {
        for (String phrase : phrases) {
            put(terms, phrase, label, "body", slug);
        }
    }

    private static void category(Map<String, Term> terms, String label, String slug, String... phrases) {
        for (String phrase : phrases) {
            put(terms, phrase, label, "category", slug);
        }
    }

    /** Enum filters in their URL form, as /vehicles writes them: PLUGIN_HYBRID is "plugin-hybrid". */
    private static void enumTerm(Map<String, Term> terms, String key, String value, String label, String... phrases) {
        for (String phrase : phrases) {
            put(terms, phrase, label, key, urlForm(value));
        }
    }

    public static String urlForm(String enumName) {
        return enumName.toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private static void put(Map<String, Term> terms, String phrase, String label, String... keyValues) {
        Map<String, String> filters = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            filters.put(keyValues[i], keyValues[i + 1]);
        }
        String key = normalise(phrase);
        terms.putIfAbsent(key, new Term(key, filters, label));
    }
}
