package com.marketwave.rental.domain.event;

import java.time.LocalDate;
import java.util.UUID;

/** The renter called it off: the owner hears, and the days are free again. */
public record RentalCancelled(UUID vehicleId, UUID bookingId, UUID ownerId, String title, String renterName,
                              LocalDate startsOn, LocalDate endsOn) implements RentalEvent {
}
