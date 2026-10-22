package com.marketwave.rental.domain.event;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** The owner accepted: the days are the renter's. */
public record RentalAccepted(UUID vehicleId, UUID bookingId, UUID renterId, String title, String slug, LocalDate startsOn,
                             LocalDate endsOn, String message, BigDecimal deposit) implements RentalEvent {
}
