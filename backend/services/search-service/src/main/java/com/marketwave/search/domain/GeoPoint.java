package com.marketwave.search.domain;

import com.marketwave.commons.core.error.BadRequestException;

/** A WGS 84 coordinate. */
public record GeoPoint(double latitude, double longitude) {

    public GeoPoint {
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new BadRequestException("INVALID_LOCATION", "Latitude must be within ±90 and longitude within ±180");
        }
    }
}
