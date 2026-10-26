package com.marketwave.rental.application.port;

import com.marketwave.rental.application.TripViews.BusSearchResult;
import com.marketwave.rental.domain.Amenity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

/** Finds approved trip buses. */
public interface TripBusSearch {

    enum Sort { DISTANCE, PRICE, RATING, SEATS }

    /**
     * @param latitude  with {@code longitude}: buses based within {@code radiusKm} of this point,
     *                  distances measured from it; both null searches the whole country
     * @param from      with {@code to}: only buses with no confirmed trip on these days, both included
     * @param minSeats  the group: buses with at least this many seats
     * @param amenities buses with all of these
     * @param text      words in the name, make, model, town or operator's name
     */
    record Query(Double latitude, Double longitude, double radiusKm, LocalDate from, LocalDate to, Integer minSeats,
                 Set<Amenity> amenities, BigDecimal maxPerKm, String text, Sort sort, int page, int size) {

        public Query {
            amenities = amenities == null ? Set.of() : Set.copyOf(amenities);
        }
    }

    BusSearchResult search(Query query);
}
