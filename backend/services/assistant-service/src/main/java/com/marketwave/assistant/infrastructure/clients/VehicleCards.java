package com.marketwave.assistant.infrastructure.clients;

import com.marketwave.assistant.domain.Card;
import tools.jackson.databind.JsonNode;

/** A vehicle for sale as a card, from a search hit or a saved ad (they have the same fields). */
public final class VehicleCards {

    private VehicleCards() {
    }

    public static Card.Vehicle vehicle(JsonNode hit) {
        return new Card.Vehicle(Json.text(hit, "slug"), Json.text(hit, "title"), Json.decimal(hit, "price"),
                Json.text(hit, "currency"), Json.integer(hit, "manufactureYear"), Json.integer(hit, "mileageKm"),
                Json.text(hit, "city"), Json.text(hit, "coverImageUrl"), Json.text(hit, "storeId") != null);
    }
}
