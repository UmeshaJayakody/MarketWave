package com.marketwave.assistant.domain;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Something the assistant's tools found, shown under its answer from the real data (the page
 * draws it; the model only talks about it). Kept with the message, so a past chat shows the
 * same cards. {@code kind} names the type in JSON.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
@JsonSubTypes({
        @JsonSubTypes.Type(value = Card.Vehicles.class, name = "vehicles"),
        @JsonSubTypes.Type(value = Card.Comparison.class, name = "comparison"),
        @JsonSubTypes.Type(value = Card.Dealers.class, name = "dealers"),
        @JsonSubTypes.Type(value = Card.Stations.class, name = "stations"),
        @JsonSubTypes.Type(value = Card.Rentals.class, name = "rentals"),
        @JsonSubTypes.Type(value = Card.Buses.class, name = "buses"),
        @JsonSubTypes.Type(value = Card.Reading.class, name = "reading"),
        @JsonSubTypes.Type(value = Card.Account.class, name = "account"),
})
public sealed interface Card {

    /** Vehicles for sale: a search, one vehicle's details, or the visitor's saved ones. */
    record Vehicles(String title, List<Vehicle> items, String moreHref) implements Card {
    }

    record Vehicle(String slug, String title, BigDecimal price, String currency, Integer year, Integer mileageKm,
                   String city, String imageUrl, boolean dealer) {
    }

    /** Two vehicles side by side, on their comparison page. */
    record Comparison(String href, String first, String second, String verdict) implements Card {
    }

    record Dealers(List<Dealer> items) implements Card {
    }

    /** {@code handle}: the dealer's website is {handle}.<marketwave's domain>. */
    record Dealer(String handle, String name, String city, String logoUrl, String tagline) {
    }

    record Stations(List<Station> items) implements Card {
    }

    record Station(String slug, String name, List<String> types, String city, Double rating, Boolean openNow,
                   Double distanceKm) {
    }

    record Rentals(List<Rental> items) implements Card {
    }

    record Rental(String slug, String title, BigDecimal dailyRate, String driverOption, String city, String imageUrl,
                  String hostName) {
    }

    record Buses(List<Bus> items) implements Card {
    }

    record Bus(String slug, String name, Integer seats, BigDecimal perKmRate, String city, String imageUrl,
               String operatorName) {
    }

    /** Help articles and guides the answer drew on. */
    record Reading(List<Link> items) implements Card {
    }

    /** The visitor's own things: pre-orders, bookings, ads, trips. */
    record Account(String title, List<Link> items) implements Card {
    }

    /** A line with a link: "Hero XPulse 200 pre-order" / "Stage 3 of 8: Shipping" / "/preorders/…". */
    record Link(String title, String detail, String href) {
    }
}
