package com.marketwave.station.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.util.UUID;

/**
 * Events station-service publishes on {@code marketwave.station.events}, keyed by station so one
 * station's events stay in order. notification-service tells owners and customers about them.
 */
public sealed interface StationEvent extends DomainEvent
        permits StationApproved, StationRejected, StationSuspended, BookingRequested, BookingAccepted, BookingDeclined, BookingCancelled, ReviewPosted {

    UUID stationId();

    @Override
    default String aggregateType() {
        return "station";
    }

    @Override
    default String aggregateId() {
        return stationId().toString();
    }
}
