package com.marketwave.listing.domain;

import com.marketwave.commons.core.error.BadRequestException;

import java.math.BigDecimal;
import java.time.Year;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * Everything the seller fills in about the vehicle and the offer. Invariants that hold
 * for every ad, whatever the entry point, are checked here.
 */
public record AdContent(
        String title,
        String description,
        int categoryId,
        int brandId,
        int modelId,
        Integer bodyTypeId,
        int manufactureYear,
        Integer registrationYear,
        Integer mileageKm,
        FuelType fuelType,
        Transmission transmission,
        VehicleCondition condition,
        Integer engineCc,
        String color,
        List<VehicleFeature> features,
        BigDecimal price,
        String currency,
        boolean negotiable,
        String country,
        String city,
        BigDecimal latitude,
        BigDecimal longitude,
        String contactPhone,
        boolean showPhone,
        Availability availability) {

    public AdContent {
        features = features == null ? List.of() : List.copyOf(features);
        availability = availability == null ? Availability.IN_STOCK : availability;
        availability.checkArrivalFrom(YearMonth.now());
        int nextYear = Year.now().getValue() + 1;
        if (manufactureYear < 1950 || manufactureYear > nextYear) {
            throw invalid("manufactureYear", "Year must be between 1950 and " + nextYear);
        }
        if (registrationYear != null && (registrationYear < manufactureYear || registrationYear > nextYear)) {
            throw invalid("registrationYear", "Registration year must be between the manufacture year and " + nextYear);
        }
        if (mileageKm != null && (mileageKm < 0 || mileageKm > 2_000_000)) {
            throw invalid("mileageKm", "Mileage looks wrong");
        }
        if (condition == VehicleCondition.BRAND_NEW && mileageKm != null && mileageKm > 1_000) {
            throw invalid("mileageKm", "A brand-new vehicle cannot have more than 1,000 km");
        }
        if (price == null || price.signum() < 0) {
            throw invalid("price", "Price must be zero or more");
        }
        if ((latitude == null) != (longitude == null)) {
            throw invalid("latitude", "Provide both latitude and longitude, or neither");
        }
        if (showPhone && (contactPhone == null || contactPhone.isBlank())) {
            throw invalid("contactPhone", "Add a phone number to show it");
        }
    }

    /** An ad for a vehicle that is in stock (most ads). */
    public AdContent(String title, String description, int categoryId, int brandId, int modelId, Integer bodyTypeId,
                     int manufactureYear, Integer registrationYear, Integer mileageKm, FuelType fuelType,
                     Transmission transmission, VehicleCondition condition, Integer engineCc, String color,
                     List<VehicleFeature> features, BigDecimal price, String currency, boolean negotiable, String country,
                     String city, BigDecimal latitude, BigDecimal longitude, String contactPhone, boolean showPhone) {
        this(title, description, categoryId, brandId, modelId, bodyTypeId, manufactureYear, registrationYear, mileageKm,
                fuelType, transmission, condition, engineCc, color, features, price, currency, negotiable, country, city,
                latitude, longitude, contactPhone, showPhone, Availability.IN_STOCK);
    }

    private static BadRequestException invalid(String field, String message) {
        return new BadRequestException("VALIDATION_FAILED", message,
                Map.of("errors", List.of(Map.of("field", field, "message", message))));
    }
}
