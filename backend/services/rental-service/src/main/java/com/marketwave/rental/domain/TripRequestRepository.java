package com.marketwave.rental.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripRequestRepository extends JpaRepository<TripRequest, UUID> {

    Optional<TripRequest> findByTravellerIdAndIdempotencyKey(UUID travellerId, String idempotencyKey);

    List<TripRequest> findByTripIdOrderByCreatedAtAsc(UUID tripId);

    List<TripRequest> findByTripIdIn(Collection<UUID> tripIds);

    boolean existsByTripIdAndStatus(UUID tripId, TripRequest.Status status);

    /** Confirmed trips of a bus touching the days from {@code from} to {@code to}, both included. */
    @Query("select r from TripRequest r where r.busId = :busId and r.status = 'CONFIRMED' and r.startsOn <= :to and r.endsOn >= :from "
            + "order by r.startsOn")
    List<TripRequest> findConfirmedOverlapping(UUID busId, LocalDate from, LocalDate to);

    /** The operator's requests in these states, ending on or after a day, soonest first. */
    @Query("select r from TripRequest r where r.ownerId = :ownerId and r.status in :statuses and r.endsOn >= :from "
            + "order by r.startsOn, r.createdAt")
    List<TripRequest> findForOwner(UUID ownerId, Collection<TripRequest.Status> statuses, LocalDate from, Limit limit);
}
