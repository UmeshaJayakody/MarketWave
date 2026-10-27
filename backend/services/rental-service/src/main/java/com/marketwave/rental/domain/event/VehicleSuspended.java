package com.marketwave.rental.domain.event;

import java.util.UUID;

/** Staff took an approved vehicle off the search. */
public record VehicleSuspended(UUID vehicleId, UUID ownerId, String title, String reason) implements RentalEvent {
}
