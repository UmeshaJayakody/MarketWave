package com.marketwave.listing.domain.assist;

import java.util.List;

/**
 * What a seller has told us about a vehicle, in words, for writing its description. Only
 * these facts may appear in a draft: nothing about history or condition the seller did not say.
 */
public record VehicleFacts(String brand, String model, int year, Integer mileageKm, String bodyType, String fuel,
                           String transmission, String condition, String color, Integer engineCc,
                           List<String> features, String city) {

    public VehicleFacts {
        features = features == null ? List.of() : List.copyOf(features);
    }

    public String name() {
        return year + " " + brand + " " + model;
    }
}
