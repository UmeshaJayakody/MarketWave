package com.marketwave.search.application.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Every asking price an ad has had and when, kept after the ad is gone, and the monthly
 * figures for a spec built from them.
 */
public interface PriceHistoryStore {

    /** What makes two ads the same spec over time (make, model, year, fuel, gearbox), and what this one asks. */
    record Observation(UUID adId, String country, String brand, String model, int year, String fuelType,
                       String transmission, BigDecimal price, String currency) {
    }

    /**
     * The ad is live at this price from {@code at}. Nothing changes while the price and spec stay
     * the same; otherwise the open period closes at {@code at} and a new one opens.
     */
    void live(Observation observation, Instant at);

    /** The ad left the market (paused, sold, expired, removed) at {@code at}: its open period closes. */
    void ended(UUID adId, Instant at);

    /** The spec to look up, in the currency of the ad that asks. */
    record Spec(String country, String brand, String model, int year, String fuelType, String transmission,
                String currency) {
    }

    /** An ad as a history question: its spec, how to name it, and its latest asking price. */
    record Subject(UUID adId, Spec spec, String brandName, String modelName, BigDecimal price, boolean live) {
    }

    Optional<Subject> subject(UUID adId);

    /**
     * One month of a spec's market: every ad live at some point that month counts once, at the
     * last price it asked that month. {@code month} is "2026-10".
     */
    record Month(String month, BigDecimal average, BigDecimal low, BigDecimal high, int ads) {
    }

    /** The months with at least one live ad, from the spec's first ad to the month of {@code until}, oldest first. */
    List<Month> months(Spec spec, Instant until);
}
