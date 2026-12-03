package com.marketwave.rental.domain.event;

import java.util.UUID;

/** A traveller reviewed the bus and its crew. */
public record TripReviewPosted(UUID busId, UUID reviewId, UUID ownerId, String busName, String authorName, int rating,
                               String comment) implements TripEvent {
}
