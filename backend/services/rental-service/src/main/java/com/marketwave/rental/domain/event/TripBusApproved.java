package com.marketwave.rental.domain.event;

import java.util.UUID;

/** An admin approved the bus: travellers can ask it for trips. */
public record TripBusApproved(UUID busId, UUID ownerId, String name, String slug) implements TripEvent {
}
