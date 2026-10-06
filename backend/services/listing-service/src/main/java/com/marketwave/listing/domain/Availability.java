package com.marketwave.listing.domain;

import com.marketwave.commons.core.error.BadRequestException;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Whether the vehicle is here to see, or on its way: a dealer's pre-order ad, with the month
 * it should arrive and the country it comes from. Buyers register for pre-orders in
 * commerce-service; an in-stock ad carries neither date nor origin.
 */
public record Availability(Type type, YearMonth expectedArrival, String originCountry) {

    public enum Type { IN_STOCK, PRE_ORDER }

    public static final Availability IN_STOCK = new Availability(Type.IN_STOCK, null, null);

    private static final Pattern COUNTRY = Pattern.compile("[A-Z]{2}");

    public Availability {
        if (type == null || type == Type.IN_STOCK) {
            type = Type.IN_STOCK;
            expectedArrival = null;
            originCountry = null;
        } else {
            if (expectedArrival == null) {
                throw invalid("expectedArrival", "Say which month the vehicle should arrive");
            }
            originCountry = originCountry == null ? null : originCountry.strip().toUpperCase();
            if (originCountry == null || !COUNTRY.matcher(originCountry).matches()) {
                throw invalid("originCountry", "Say which country the vehicle comes from");
            }
        }
    }

    public static Availability of(Type type, YearMonth expectedArrival, String originCountry) {
        return new Availability(type, expectedArrival, originCountry);
    }

    /**
     * For what a seller sends: the arrival month within the next two years. A late shipment
     * can stay listed for a while (up to a year past the month); a date years away is a typo.
     * Not checked when reading a stored ad, so an old pre-order still loads.
     */
    public void checkArrivalFrom(YearMonth now) {
        if (preOrder() && (expectedArrival.isBefore(now.minusMonths(12)) || expectedArrival.isAfter(now.plusMonths(24)))) {
            throw invalid("expectedArrival", "The arrival month must be within the next two years");
        }
    }

    public boolean preOrder() {
        return type == Type.PRE_ORDER;
    }

    private static BadRequestException invalid(String field, String message) {
        return new BadRequestException("VALIDATION_FAILED", message,
                Map.of("errors", List.of(Map.of("field", field, "message", message))));
    }
}
