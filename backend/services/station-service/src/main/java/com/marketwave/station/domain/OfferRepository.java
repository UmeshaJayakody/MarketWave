package com.marketwave.station.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OfferRepository extends JpaRepository<Offer, UUID> {

    /** Offers not yet over, soonest first: the running ones and the ones to come. */
    @Query("select o from Offer o where o.stationId = :stationId and o.endsOn >= :today order by o.startsOn, o.createdAt")
    List<Offer> findCurrent(UUID stationId, LocalDate today);

    List<Offer> findByStationIdOrderByStartsOnDesc(UUID stationId);

    Optional<Offer> findByIdAndStationId(UUID id, UUID stationId);
}
