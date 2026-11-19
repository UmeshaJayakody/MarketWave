package com.marketwave.assistant.infrastructure.clients;

import com.marketwave.assistant.application.port.VehicleFinder;
import com.marketwave.assistant.domain.Card;
import com.marketwave.assistant.infrastructure.clients.MarketplaceApis.SearchApi;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

/** The vehicle search, for offline answers: the visitor's words as keywords, closest matches first. */
@Component
public class HttpVehicleFinder implements VehicleFinder {

    private final SearchApi search;
    private final Guarded guarded;

    public HttpVehicleFinder(SearchApi search, Guarded guarded) {
        this.search = search;
        this.guarded = guarded;
    }

    @Override
    public List<Card.Vehicle> find(String words, int limit) {
        return guarded.call("search", () -> search.ads(Map.of("q", words, "match", "relaxed", "limit", String.valueOf(limit))))
                .map(result -> Json.items(result).stream().map(HttpVehicleFinder::vehicle).toList())
                .orElse(List.of());
    }

    /** A search hit or a saved ad (the same fields). */
    public static Card.Vehicle vehicle(JsonNode hit) {
        return new Card.Vehicle(Json.text(hit, "slug"), Json.text(hit, "title"), Json.decimal(hit, "price"),
                Json.text(hit, "currency"), Json.integer(hit, "manufactureYear"), Json.integer(hit, "mileageKm"),
                Json.text(hit, "city"), Json.text(hit, "coverImageUrl"), Json.text(hit, "storeId") != null);
    }
}
