package com.marketwave.listing.application.port;

import java.math.BigDecimal;

/**
 * What a vehicle is worth on the market, from search-service (which has every live ad). A
 * synchronous call to another service, so it can fail: callers show the vehicle anyway and
 * say the estimate is unavailable.
 */
public interface PriceEstimator {

    /** Slugs for the make and model, the fuel as an enum name (or null). */
    record PriceQuestion(String country, String brand, String model, int year, Integer mileageKm, String fuelType) {
    }

    /** @param basis what it is based on, e.g. "14 Toyota Aqua ads from 2016 to 2018" */
    record Estimate(BigDecimal value, BigDecimal low, BigDecimal high, String currency, int comparables, String basis,
                    String confidence) {
    }

    sealed interface EstimateResult {
        record Available(Estimate estimate) implements EstimateResult {
        }

        /** search-service answered: too few similar ads to say. */
        record NotEnoughData() implements EstimateResult {
        }

        /** search-service did not answer (down, slow, or its circuit is open). */
        record Unavailable() implements EstimateResult {
        }
    }

    EstimateResult estimate(PriceQuestion question);
}
