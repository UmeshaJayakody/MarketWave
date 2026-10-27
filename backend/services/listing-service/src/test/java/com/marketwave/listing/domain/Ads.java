package com.marketwave.listing.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Test data builders for ads. */
public final class Ads {

    private Ads() {
    }

    public static AdContent aqua() {
        return new AdContent("Toyota Aqua 2017, low mileage", "Well maintained, first owner.", 1, 1, 1, 2,
                2017, 2018, 62_000, FuelType.HYBRID, Transmission.AUTOMATIC, VehicleCondition.USED, 1500, "White",
                List.of(VehicleFeature.AIR_CONDITIONING, VehicleFeature.REVERSE_CAMERA), new BigDecimal("6750000"),
                "LKR", true, "LK", "Colombo", null, null, "+94 77 123 4567", true);
    }

    public static VehicleAd draft() {
        return VehicleAd.draft(UUID.randomUUID(), null, aqua());
    }

    /** A draft with one processed photo, ready to submit. */
    public static VehicleAd draftWithPhoto() {
        VehicleAd ad = draft();
        addReadyPhoto(ad);
        return ad;
    }

    public static AdMedia addReadyPhoto(VehicleAd ad) {
        AdMedia photo = ad.addMedia(MediaView.FRONT, "image/jpeg", 1_000_000, 20);
        photo.uploaded(1_000_000);
        photo.processed(1600, 1200, "t", "m", "l");
        return photo;
    }
}
