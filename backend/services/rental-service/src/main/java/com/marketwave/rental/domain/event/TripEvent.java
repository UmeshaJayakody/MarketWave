package com.marketwave.rental.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.util.UUID;

/**
 * The trip planner's events, on {@code marketwave.rental.events} with the rentals' but keyed by
 * bus, so one bus's events stay in order. notification-service tells operators and travellers.
 */
public sealed interface TripEvent extends DomainEvent
        permits TripBusApproved, TripBusRejected, TripRequested, TripQuoted, TripDeclined, TripConfirmed, TripWithdrawn,
        TripCompleted, TripReviewPosted {

    UUID busId();

    @Override
    default String aggregateType() {
        return "trip-bus";
    }

    @Override
    default String aggregateId() {
        return busId().toString();
    }
}
