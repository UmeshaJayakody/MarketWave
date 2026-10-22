package com.marketwave.rental.domain.event;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** The owner noted the deposit the renter paid them. */
public record DepositRecorded(UUID vehicleId, UUID bookingId, UUID renterId, String title, BigDecimal amount,
                              LocalDate paidOn) implements RentalEvent {
}
