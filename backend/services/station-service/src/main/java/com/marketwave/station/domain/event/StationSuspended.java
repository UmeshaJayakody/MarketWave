package com.marketwave.station.domain.event;

import java.util.UUID;

/** A moderator took a station off the map, saying why. */
public record StationSuspended(UUID stationId, UUID ownerId, String name, String reason) implements StationEvent {
}
