package com.marketwave.rental.domain.event;

import java.util.UUID;

/** The trip is done: the traveller is asked for a review. */
public record TripCompleted(UUID busId, UUID requestId, UUID travellerId, UUID tripId, String busName) implements TripEvent {
}
