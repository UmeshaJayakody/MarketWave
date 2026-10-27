package com.marketwave.rental.domain.event;

import java.util.UUID;

/** The vehicle is back: the renter is asked for a review. */
public record RentalCompleted(UUID vehicleId, UUID bookingId, UUID renterId, String title, String slug) implements RentalEvent {
}
