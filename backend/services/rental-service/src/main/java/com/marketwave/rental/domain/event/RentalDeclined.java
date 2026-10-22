package com.marketwave.rental.domain.event;

import java.time.LocalDate;
import java.util.UUID;

/** The owner declined, perhaps saying why or suggesting other days. */
public record RentalDeclined(UUID vehicleId, UUID bookingId, UUID renterId, String title, String slug, LocalDate startsOn,
                             LocalDate endsOn, String message) implements RentalEvent {
}
