package com.marketwave.rental.domain.event;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** A renter asked for days; the owner answers. */
public record RentalRequested(UUID vehicleId, UUID bookingId, UUID ownerId, String title, String renterName,
                              LocalDate startsOn, LocalDate endsOn, boolean withDriver, BigDecimal total) implements RentalEvent {
}
