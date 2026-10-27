package com.marketwave.rental.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.util.UUID;

/**
 * Events rental-service publishes on {@code marketwave.rental.events}, keyed by vehicle so one
 * vehicle's events stay in order. notification-service tells owners and renters about them;
 * chat-service keeps the vehicles people message about.
 */
public sealed interface RentalEvent extends DomainEvent
        permits VehicleApproved, VehicleRejected, VehicleSuspended, RentalRequested, RentalAccepted, RentalDeclined,
        RentalCancelled, RentalCompleted, DepositRecorded, RentalReviewPosted {

    UUID vehicleId();

    @Override
    default String aggregateType() {
        return "rental-vehicle";
    }

    @Override
    default String aggregateId() {
        return vehicleId().toString();
    }
}
