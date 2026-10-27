package com.marketwave.station.application.port;

import com.marketwave.station.application.StationViews.SearchResult;
import com.marketwave.station.domain.Connector;
import com.marketwave.station.domain.StationType;

import java.time.Instant;

/** Approved stations near a point, filtered and sorted: PostGIS in the database, behind a port. */
public interface StationSearch {

    enum Sort { DISTANCE, RATING }

    /**
     * @param latitude  with {@code longitude}, the point to search around; both null: the whole country
     * @param openNow   only stations open at {@code now}
     * @param withOffer only stations with an offer running today
     */
    record Query(Double latitude, Double longitude, double radiusKm, StationType type, Connector connector,
                 boolean openNow, boolean withOffer, String text, Sort sort, int page, int size, Instant now) {
    }

    SearchResult search(Query query);
}
