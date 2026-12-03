package com.marketwave.assistant.infrastructure.tools;

import com.marketwave.assistant.application.port.Lookups;
import com.marketwave.assistant.domain.AnswerPart;
import com.marketwave.assistant.domain.Asker;
import com.marketwave.assistant.domain.Card;
import com.marketwave.assistant.domain.Topic;
import com.marketwave.assistant.infrastructure.clients.Guarded;
import com.marketwave.assistant.infrastructure.clients.Json;
import com.marketwave.assistant.infrastructure.clients.MarketplaceApis.SearchApi;
import com.marketwave.assistant.infrastructure.clients.VehicleCards;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Answers without a model. The search's rules read the question (the town, the kind of
 * vehicle, the price: never the model, so this is instant), {@link Topic} says what it's about,
 * and the matching tool runs with what was read: "EV charging station in Colombo" finds
 * charging stations near Colombo. A question that's plainly for the help finds nothing here.
 */
@Component
public class RuleLookups implements Lookups {

    /** What the reader can find that makes a question about vehicles for sale. */
    static final Set<String> VEHICLE_FILTERS = Set.of("category", "brand", "model", "body", "fuel", "transmission",
            "condition", "yearMin", "yearMax", "priceMin", "priceMax", "mileageMax", "availability");

    private final SearchApi search;
    private final MarketplaceTools marketplace;
    private final AccountTools account;
    private final Guarded guarded;

    public RuleLookups(SearchApi search, MarketplaceTools marketplace, AccountTools account, Guarded guarded) {
        this.search = search;
        this.marketplace = marketplace;
        this.account = account;
        this.guarded = guarded;
    }

    /** What the rules read: the filters for /search/ads, the leftover words, and the labels of what they understood. */
    record Reading(Map<String, String> filters, String keywords, List<String> labels, String queryString) {

        static final Reading NOTHING = new Reading(Map.of(), null, List.of(), null);

        /** "Colombo" from near=colombo. */
        String town() {
            String near = filters.get("near");
            if (near == null) {
                return null;
            }
            return labels.stream().filter(label -> label.startsWith("Near "))
                    .map(label -> label.substring(5).replaceFirst("\\s*\\(.*$", ""))
                    .findFirst()
                    .orElse(near.substring(0, 1).toUpperCase(Locale.ROOT) + near.substring(1).replace('-', ' '));
        }
    }

    @Override
    public Found lookUp(String question, Asker asker) {
        Reading reading = read(question);
        Topic topic = Topic.of(question, reading.filters().keySet().stream().anyMatch(VEHICLE_FILTERS::contains),
                asker.isSignedIn());
        List<AnswerPart> parts = new ArrayList<>();
        ToolContext context = new ToolContext(Map.of(ToolRun.KEY, new ToolRun(asker, parts::add)));
        String town = reading.town();
        String near = town == null ? "" : " near " + town;
        String summary = switch (topic) {
            case STATIONS -> {
                String type = Topic.stationType(question);
                marketplace.findStations(type, town, null, null, context);
                yield (type == null ? "stations" : type.toLowerCase(Locale.ROOT) + " stations") + near;
            }
            case TRIP_BUSES -> {
                marketplace.findTripBuses(town, null, null, null, context);
                yield "buses for group trips" + near;
            }
            case RENTALS -> {
                Boolean driver = Topic.withDriver(question);
                marketplace.findRentals(town, null, null, null, driver, null, context);
                yield "vehicles to rent" + (Boolean.TRUE.equals(driver) ? " with a driver" : "") + near;
            }
            case DEALERS -> {
                marketplace.findDealers(null, town, context);
                yield "dealers" + (town == null ? "" : " in " + town);
            }
            case VEHICLES -> {
                String what = "vehicles for sale: " + reading.labels().stream()
                        .filter(label -> !label.startsWith("Near ")).collect(Collectors.joining(", "));
                if (vehicles(reading.filters(), reading.keywords(), parts) || town == null) {
                    yield what + near;
                }
                // Nothing near the town: the same from anywhere, said so.
                Map<String, String> anywhere = new LinkedHashMap<>(reading.filters());
                anywhere.remove("near");
                anywhere.remove("radiusKm");
                vehicles(anywhere, reading.keywords(), parts);
                yield what + " (none" + near + ", so from anywhere in the country)";
            }
            case MY_PREORDERS -> {
                account.myPreorders(context);
                yield "your pre-orders";
            }
            case MY_ADS -> {
                account.myAds(context);
                yield "your ads";
            }
            case MY_BOOKINGS -> {
                account.myBookings(context);
                yield "your bookings";
            }
            case MY_TRIPS -> {
                account.myTrips(context);
                yield "your trips";
            }
            case MY_SAVED -> {
                account.mySavedVehicles(context);
                yield "your saved vehicles";
            }
            case HELP -> null;
        };
        List<Card> cards = parts.stream().filter(AnswerPart.Found.class::isInstance)
                .map(part -> ((AnswerPart.Found) part).card()).toList();
        return new Found(topic, summary, cards);
    }

    /**
     * The reader's filters, with its leftover words when they still find something.
     *
     * @return whether anything was found
     */
    private boolean vehicles(Map<String, String> filters, String keywords, List<AnswerPart> parts) {
        Map<String, String> query = new LinkedHashMap<>(filters);
        query.put("limit", String.valueOf(MarketplaceTools.SHOWN));
        if (keywords != null) {
            query.put("q", keywords);
        }
        List<JsonNode> hits = hits(query);
        if (hits.isEmpty() && query.remove("q") != null) {
            hits = hits(query);
        }
        if (hits.isEmpty()) {
            return false;
        }
        String more = filters.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("&"));
        parts.add(new AnswerPart.Found(new Card.Vehicles(null, hits.stream().map(VehicleCards::vehicle).toList(),
                "/vehicles?" + more)));
        return true;
    }

    private List<JsonNode> hits(Map<String, String> query) {
        return guarded.call("search", () -> search.ads(query)).map(Json::items).orElse(List.of());
    }

    private Reading read(String question) {
        Optional<JsonNode> read = guarded.call("search", () -> search.understand(question, true));
        if (read.isEmpty()) {
            return Reading.NOTHING;
        }
        JsonNode reading = read.get();
        Map<String, String> filters = new LinkedHashMap<>();
        reading.path("filters").properties().forEach(entry -> filters.put(entry.getKey(), entry.getValue().asString()));
        List<String> labels = new ArrayList<>();
        reading.path("understood").forEach(item -> labels.add(Json.text(item, "label")));
        return new Reading(filters, Json.text(reading, "keywords"), labels, Json.text(reading, "queryString"));
    }
}
