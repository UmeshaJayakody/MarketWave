package com.marketwave.listing.api.dto;

import com.marketwave.listing.domain.AdContent;
import com.marketwave.listing.domain.AdReport;
import com.marketwave.listing.domain.Availability;
import com.marketwave.listing.domain.FuelType;
import com.marketwave.listing.domain.MediaView;
import com.marketwave.listing.domain.Transmission;
import com.marketwave.listing.domain.VehicleCondition;
import com.marketwave.listing.domain.VehicleFeature;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

public final class ListingRequests {

    private ListingRequests() {
    }

    /** Create or replace an ad's content. */
    public record SaveAd(
            @NotBlank @Size(min = 8, max = 120) String title,
            @Size(max = 5000) String description,
            @NotNull Integer categoryId,
            @NotNull Integer brandId,
            @NotNull Integer modelId,
            Integer bodyTypeId,
            @NotNull @Min(1950) @Max(2100) Integer manufactureYear,
            @Min(1950) @Max(2100) Integer registrationYear,
            @Min(0) @Max(2_000_000) Integer mileageKm,
            FuelType fuelType,
            Transmission transmission,
            @NotNull VehicleCondition condition,
            @Min(50) @Max(20_000) Integer engineCc,
            @Size(max = 40) String color,
            @Size(max = 30) List<VehicleFeature> features,
            @NotNull @DecimalMin("0") @Digits(integer = 13, fraction = 2) BigDecimal price,
            @NotBlank @Pattern(regexp = "[A-Za-z]{3}") String currency,
            boolean negotiable,
            @NotBlank @Size(min = 2, max = 2) String country,
            @NotBlank @Size(max = 100) String city,
            @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
            @Size(max = 30) @Pattern(regexp = "^[+0-9 ()-]*$", message = "may contain only digits, spaces and + ( ) -") String contactPhone,
            boolean showPhone,
            // Post for a dealer store the seller owns or manages; only read when creating.
            UUID storeId,
            // A dealer's vehicle on its way: the month it should arrive and where from. Default in stock.
            Availability.Type availability,
            YearMonth expectedArrival,
            @Size(max = 2) String originCountry) {

        public AdContent toContent() {
            return new AdContent(title, description, categoryId, brandId, modelId, bodyTypeId, manufactureYear,
                    registrationYear, mileageKm, fuelType, transmission, condition, engineCc, color, features, price,
                    currency, negotiable, country, city, latitude, longitude, contactPhone, showPhone,
                    Availability.of(availability, expectedArrival, originCountry));
        }
    }

    public record RequestUpload(@NotNull MediaView view, @NotBlank String contentType, @Positive long sizeBytes) {
    }

    public record ChangePhotoView(@NotNull MediaView view) {
    }

    public record ReorderPhotos(@NotEmpty List<@NotNull UUID> photoIds) {
    }

    public record Reason(@NotBlank @Size(max = 500) String reason) {
    }

    public record Report(@NotNull AdReport.Reason reason, @Size(max = 1000) String details) {
    }

    public record CloseReport(boolean actionTaken, @Size(max = 500) String resolution) {
    }
}
