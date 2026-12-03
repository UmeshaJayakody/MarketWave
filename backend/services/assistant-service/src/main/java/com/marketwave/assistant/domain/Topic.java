package com.marketwave.assistant.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What a question is plainly about, by its words alone, for answers without a model: then the
 * right lookup runs (charging stations near Colombo, not every ad that says "Colombo"). Checked
 * in order, so "rent a bus for a trip" is a trip and "EV charging station" is a station, not an
 * electric car. A question none of them fits is about vehicles if the search's reader found
 * vehicle filters in it, and otherwise one for the help.
 */
public enum Topic {
    MY_PREORDERS, MY_ADS, MY_BOOKINGS, MY_TRIPS, MY_SAVED,
    STATIONS, TRIP_BUSES, RENTALS, DEALERS, VEHICLES, HELP;

    private static final Pattern MY_PREORDERS_WORDS = Pattern.compile("\\bmy\\b.*\\bpre-?orders?\\b|\\bpre-?orders?\\b.*\\bmine\\b");
    private static final Pattern MY_ADS_WORDS = Pattern.compile("\\bmy\\b.*\\b(ads?|listings?)\\b");
    private static final Pattern MY_BOOKINGS_WORDS = Pattern.compile("\\bmy\\b.*\\b(bookings?|rentals?|appointments?)\\b");
    private static final Pattern MY_TRIPS_WORDS = Pattern.compile("\\bmy\\b.*\\btrips?\\b");
    private static final Pattern MY_SAVED_WORDS = Pattern.compile("\\b(my saved|i saved|saved (ads|vehicles|cars)|my (hearted|favourites?|favorites?))\\b");
    private static final Pattern STATION_WORDS = Pattern.compile(
            "\\b(charging|charger|chargers|charge point|ev station|car wash|wash|washing|service station|service centre|"
            + "service center|repair|repairs|mechanic)\\b|(?<!wagon )\\bstations?\\b(?! wagon)");
    private static final Pattern TRIP_WORDS = Pattern.compile(
            "\\b(bus|buses|coach|coaches)\\b.*\\b(trip|tour|hire|pilgrimage|outing|wedding|excursion|group)\\b|"
            + "\\b(trip|tour|hire|pilgrimage|outing|wedding|excursion|group)\\b.*\\b(bus|buses|coach|coaches)\\b|\\btrip planner\\b");
    private static final Pattern RENTAL_WORDS = Pattern.compile("\\b(rent|renting|rental|rentals|hire|hiring)\\b");
    private static final Pattern DEALER_WORDS = Pattern.compile("\\b(dealers?|dealerships?|showrooms?)\\b");
    private static final Pattern HOW_TO = Pattern.compile(
            "^(how|what|why|when|can|do|does|is|are|should|who|which (page|plan))\\b|\\b(how (do|does|can|to|much|many|long))\\b");

    /**
     * @param vehicleFilters the search's reader found vehicle filters in the question (a make,
     *                       a kind of vehicle, a price...)
     * @param signedIn       a visitor's own things are only looked up for an account
     */
    public static Topic of(String question, boolean vehicleFilters, boolean signedIn) {
        String text = question == null ? "" : question.toLowerCase(Locale.ROOT).replace('’', '\'');
        if (signedIn) {
            if (MY_PREORDERS_WORDS.matcher(text).find()) {
                return MY_PREORDERS;
            }
            if (MY_TRIPS_WORDS.matcher(text).find()) {
                return MY_TRIPS;
            }
            if (MY_BOOKINGS_WORDS.matcher(text).find()) {
                return MY_BOOKINGS;
            }
            if (MY_SAVED_WORDS.matcher(text).find()) {
                return MY_SAVED;
            }
            if (MY_ADS_WORDS.matcher(text).find()) {
                return MY_ADS;
            }
        }
        if (STATION_WORDS.matcher(text).find()) {
            return STATIONS;
        }
        if (TRIP_WORDS.matcher(text).find()) {
            return TRIP_BUSES;
        }
        if (RENTAL_WORDS.matcher(text).find()) {
            return RENTALS;
        }
        if (DEALER_WORDS.matcher(text).find() && !HOW_TO.matcher(text).find()) {
            return DEALERS;
        }
        if (vehicleFilters && !HOW_TO.matcher(text).find()) {
            return VEHICLES;
        }
        return HELP;
    }

    /** For stations: CHARGING, WASH or SERVICE from the question's words, or null for any. */
    public static String stationType(String question) {
        String text = question == null ? "" : question.toLowerCase(Locale.ROOT);
        if (text.matches("(?s).*\\b(charg\\w*|ev)\\b.*")) {
            return "CHARGING";
        }
        if (text.matches("(?s).*\\bwash\\w*\\b.*")) {
            return "WASH";
        }
        if (text.matches("(?s).*\\b(service|repair\\w*|mechanic)\\b.*")) {
            return "SERVICE";
        }
        return null;
    }

    /** For rentals: true for "with a driver", false for "self drive", null when not said. */
    public static Boolean withDriver(String question) {
        String text = question == null ? "" : question.toLowerCase(Locale.ROOT);
        if (text.matches("(?s).*\\b(self[- ]drive|drive (it )?myself|without a driver)\\b.*")) {
            return false;
        }
        if (text.matches("(?s).*\\b(with (a )?driver|chauffeur)\\b.*")) {
            return true;
        }
        return null;
    }
}
