package com.marketwave.rental.application.port;

import com.marketwave.rental.application.RentalViews.SearchResult;
import com.marketwave.rental.domain.Transmission;
import com.marketwave.rental.domain.VehicleCategory;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Finds approved vehicles to rent. */
public interface RentalSearch {

    enum Sort { DISTANCE, PRICE, RATING }

    /** What the renter needs from a driver: either way, to drive themselves, or the owner's driver. */
    enum Driver { ANY, SELF_DRIVE, WITH_DRIVER }

    /**
     * @param latitude  with {@code longitude}: search within {@code radiusKm} of this point, and
     *                  measure distances from it; both null searches the whole country
     * @param from      with {@code to}: only vehicles free on all these days (no accepted booking,
     *                  no blocked day), both included
     * @param text      words in the title, make, model, town or owner's name
     */
    record Query(Double latitude, Double longitude, double radiusKm, VehicleCategory category, LocalDate from,
                 LocalDate to, Driver driver, Integer minSeats, Transmission transmission, BigDecimal maxDailyRate,
                 String text, Sort sort, int page, int size) {
    }

    SearchResult search(Query query);
}
