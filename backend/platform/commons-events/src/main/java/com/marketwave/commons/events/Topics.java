package com.marketwave.commons.events;

/** One topic per publishing service; the event type travels in the envelope and a header. */
public final class Topics {

    public static final String IDENTITY_EVENTS = "marketwave.identity.events";
    public static final String LISTING_EVENTS = "marketwave.listing.events";
    public static final String SEARCH_EVENTS = "marketwave.search.events";
    public static final String SITE_EVENTS = "marketwave.site.events";
    public static final String CHAT_EVENTS = "marketwave.chat.events";
    public static final String COMMERCE_EVENTS = "marketwave.commerce.events";
    public static final String NOTIFICATION_EVENTS = "marketwave.notification.events";
    public static final String STATION_EVENTS = "marketwave.station.events";
    public static final String RENTAL_EVENTS = "marketwave.rental.events";

    /** Suffix Spring Kafka's dead-letter recoverer appends by default. */
    public static final String DEAD_LETTER_SUFFIX = "-dlt";

    public static final String HEADER_EVENT_TYPE = "mw-event-type";
    public static final String HEADER_EVENT_ID = "mw-event-id";

    private Topics() {
    }
}
