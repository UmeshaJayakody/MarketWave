package com.marketwave.rental.domain.event;

import java.util.UUID;

/** The operator can't take the trip. */
public record TripDeclined(UUID busId, UUID requestId, UUID travellerId, UUID tripId, String busName, String tripTitle,
                           String message) implements TripEvent {
}
