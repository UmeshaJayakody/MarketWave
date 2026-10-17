package com.marketwave.station.domain.event;

import java.util.UUID;

/** An admin turned a new station down, saying why; the owner can fix it and send it again. */
public record StationRejected(UUID stationId, UUID ownerId, String name, String reason) implements StationEvent {
}
