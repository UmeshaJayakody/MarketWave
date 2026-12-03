package com.marketwave.notification.domain;

/**
 * What a notification is about, which is what people choose channels for. Each category has
 * defaults and says which channels people may turn off.
 */
public enum Category {

    /** Welcome and account news: always in the app, never by email (security emails come from identity-service). */
    ACCOUNT(true, false, false, false),
    /** Your ads: approved, needs changes, expired, taken down. */
    LISTINGS(true, true, true, true),
    /** New vehicles matching your saved searches. */
    SAVED_SEARCHES(true, true, true, true),
    /** Messages that arrive while you are away. Chat has its own unread badge, so email only. */
    MESSAGES(false, true, false, true),
    /** Receipts and failed payments: always sent, in the app and by email. */
    PAYMENTS(true, true, false, false),
    /** Outbid, won, and how your own auctions ended. */
    AUCTIONS(true, true, true, true),
    /** Pre-orders (stored under their old name): registrations for your vehicles, each stage of yours, deposits and messages. */
    RESERVATIONS(true, true, true, true),
    /** Vehicles that fit your wanted requests: found when listed, or offered by their seller. */
    WANTED(true, true, true, true),
    /** Stations: your station approved or turned down, its bookings and reviews, and answers to your bookings. */
    STATIONS(true, true, true, true),
    /** Rentals: your vehicle approved or turned down, requests for it, and answers to your requests. */
    RENTALS(true, true, true, true),
    /** Trips: your bus approved or turned down, trip requests and confirmations, and operators' prices for your trips. */
    TRIPS(true, true, true, true);

    private final boolean inAppByDefault;
    private final boolean emailByDefault;
    private final boolean inAppAdjustable;
    private final boolean emailAdjustable;

    Category(boolean inAppByDefault, boolean emailByDefault, boolean inAppAdjustable, boolean emailAdjustable) {
        this.inAppByDefault = inAppByDefault;
        this.emailByDefault = emailByDefault;
        this.inAppAdjustable = inAppAdjustable;
        this.emailAdjustable = emailAdjustable;
    }

    public boolean inAppByDefault() { return inAppByDefault; }
    public boolean emailByDefault() { return emailByDefault; }
    public boolean inAppAdjustable() { return inAppAdjustable; }
    public boolean emailAdjustable() { return emailAdjustable; }
}
