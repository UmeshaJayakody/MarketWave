package com.marketwave.station.domain.event;

import java.time.Instant;
import java.util.UUID;

/** The owner declined a booking, perhaps with a message. */
public record BookingDeclined(UUID stationId, UUID bookingId, UUID customerId, String stationName, String stationSlug, String serviceName, Instant startsAt, String message) implements StationEvent {
}
