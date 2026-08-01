package com.marketwave.search.application.port;

import java.util.Optional;

/**
 * Reads a search sentence with a language model, for phrasings the rules do not know ("room
 * for my big family", "something cheap to run"). The model's answer is a suggestion only:
 * every value is checked against MarketWave's own vocabulary before it becomes a filter.
 */
public interface QueryReader {

    /** Whether a model is configured at all. */
    boolean available();

    /** Empty when there is no model or it failed, timed out or is being rested. */
    Optional<Reading> read(String query);

    /**
     * What the model says the sentence asks for. Every field is optional; names are as the
     * model wrote them (make and model names, body types, places), enums as listed in the prompt.
     */
    record Reading(String make, String model, String bodyType, String fuel, String transmission, String condition,
                   Long priceMin, Long priceMax, Integer yearMin, Integer yearMax, Integer mileageMax,
                   String place, String keywords) {
    }
}
