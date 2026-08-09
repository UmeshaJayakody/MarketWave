package com.marketwave.search.application.port;

import com.marketwave.search.domain.PriceModel;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Live ads to compare a vehicle with, from the read model. */
public interface ComparableAds {

    /**
     * Which ads count as similar. {@code model} or {@code bodyType} narrows it (one of them is
     * set); {@code fuelType} too, when given. {@code excludeAdId} leaves out the ad being judged.
     */
    record Similarity(String country, String brand, String model, String bodyType, int yearFrom, int yearTo,
                      String fuelType, UUID excludeAdId) {
    }

    /** Comparables, the closest years first, with the names to describe them by. */
    record Found(List<PriceModel.Comparable> comparables, String currency, String brandName, String modelName,
                 String bodyTypeName) {
    }

    Found find(Similarity similarity, int limit);

    /** A live ad as a pricing question: what it is, and what it asks. */
    record Subject(UUID adId, String country, String brand, String model, String bodyType, int year, Integer mileageKm,
                   String fuelType, BigDecimal price, String currency) {
    }

    Optional<Subject> subject(UUID adId);
}
