package com.marketwave.rental.domain.event;

import java.util.UUID;

/** A renter reviewed the vehicle; the owner may reply. */
public record RentalReviewPosted(UUID vehicleId, UUID reviewId, UUID ownerId, String title, String authorName, int rating,
                                 String comment) implements RentalEvent {
}
