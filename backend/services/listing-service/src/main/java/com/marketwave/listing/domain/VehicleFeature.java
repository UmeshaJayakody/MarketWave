package com.marketwave.listing.domain;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** Fixed catalog of features sellers can tick, so they are filterable and translatable (not free text). */
public enum VehicleFeature {
    AIR_CONDITIONING("Air conditioning"),
    POWER_STEERING("Power steering"),
    POWER_WINDOWS("Power windows"),
    ABS("ABS brakes"),
    AIRBAGS("Airbags"),
    REVERSE_CAMERA("Reverse camera"),
    PARKING_SENSORS("Parking sensors"),
    CRUISE_CONTROL("Cruise control"),
    KEYLESS_ENTRY("Keyless entry"),
    PUSH_START("Push start"),
    NAVIGATION("Navigation"),
    BLUETOOTH("Bluetooth audio"),
    SUNROOF("Sunroof"),
    LEATHER_SEATS("Leather seats"),
    ALLOY_WHEELS("Alloy wheels"),
    FOUR_WHEEL_DRIVE("4WD / AWD"),
    TURBO("Turbo"),
    LANE_ASSIST("Lane assist"),
    ADAPTIVE_HEADLIGHTS("LED / adaptive headlights"),
    ONE_OWNER("Single owner"),
    SERVICE_HISTORY("Full service history");

    private final String label;

    VehicleFeature(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<VehicleFeature> fromKey(String key) {
        return Arrays.stream(values()).filter(feature -> feature.key().equals(key)).findFirst();
    }
}
