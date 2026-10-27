package com.marketwave.rental.domain.event;

import java.util.UUID;

/** An admin approved the vehicle: it is on the search. */
public record VehicleApproved(UUID vehicleId, UUID ownerId, String title, String slug) implements RentalEvent {
}
