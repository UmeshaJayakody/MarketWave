package com.marketwave.station.application.port;

import com.marketwave.station.application.StationViews.SearchResult;
import com.marketwave.station.application.StationViews.StationStats;
import com.marketwave.station.domain.Connector;
import com.marketwave.station.domain.StationType;

import java.time.Instant;
import java.util.Set;

/** Approved stations near a point, filtered and sorted: PostGIS in the database, behind a port. */
public interface StationSearch {

    enum Sort { DISTANCE, RATING }

    /**
     * @param latitude  with {@code longitude}, the point to search around; both null: the whole country
     * @param types     stations of any of these types; empty: every type
     * @param openNow   only stations open at {@code now}
     * @param withOffer only stations with an offer running today
     */
    record Query(Double latitude, Double longitude, double radiusKm, Set<StationType> types, Connector connector,
                 boolean openNow, boolean withOffer, String text, Sort sort, int page, int size, Instant now) {
    }

    SearchResult search(Query query);

    /** Approved stations in numbers: charging (with each connector's chargers and power) and service or wash. */
    StationStats stats(Instant now);
}
