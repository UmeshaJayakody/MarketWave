package com.marketwave.rental.domain.event;

import java.util.UUID;

/** An admin turned the vehicle down; the owner fixes it and sends it again. */
public record VehicleRejected(UUID vehicleId, UUID ownerId, String title, String reason) implements RentalEvent {
}
