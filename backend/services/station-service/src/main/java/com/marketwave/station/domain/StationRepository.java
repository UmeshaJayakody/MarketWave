package com.marketwave.station.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StationRepository extends JpaRepository<Station, UUID> {

    Optional<Station> findBySlug(String slug);

    List<Station> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    List<Station> findByStatusOrderBySubmittedAtAsc(StationStatus status, Limit limit);

    /**
     * Locks the station's row until the transaction ends. Accepting bookings takes it first, so
     * two owners' tabs accepting the last bay at the same time run one after the other.
     */
    @Query(value = "select id from stations where id = :id for update", nativeQuery = true)
    Optional<UUID> lockById(UUID id);
}
