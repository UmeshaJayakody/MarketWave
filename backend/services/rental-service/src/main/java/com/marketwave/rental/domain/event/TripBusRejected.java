package com.marketwave.rental.domain.event;

import java.util.UUID;

/** An admin turned the bus down, or took it down. */
public record TripBusRejected(UUID busId, UUID ownerId, String name, String reason, boolean suspended) implements TripEvent {
}
