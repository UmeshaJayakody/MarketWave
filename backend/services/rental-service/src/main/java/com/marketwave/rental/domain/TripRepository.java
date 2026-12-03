package com.marketwave.rental.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripRepository extends JpaRepository<Trip, UUID> {

    List<Trip> findByTravellerIdOrderByStartsOnDesc(UUID travellerId, Limit limit);

    /** Locks the trip's row until the transaction ends: confirmations for one trip run one after another. */
    @Query(value = "select id from trips where id = :id for update", nativeQuery = true)
    Optional<UUID> lockById(UUID id);
}
