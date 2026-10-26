package com.marketwave.rental.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface HostRepository extends JpaRepository<Host, UUID> {

    Optional<Host> findByUserId(UUID userId);

    Optional<Host> findBySlug(String slug);

    /** Locks the owner's row until the transaction ends (taken after a vehicle's, never before). */
    @Query(value = "select id from rental_hosts where id = :id for update", nativeQuery = true)
    Optional<UUID> lockById(UUID id);

    /** The directory: owners with at least one vehicle or trip bus on the search, best rated first. */
    @Query("select h from Host h where (exists (select 1 from RentalVehicle v where v.hostId = h.id and v.status = 'APPROVED') "
            + "or exists (select 1 from TripBus b where b.hostId = h.id and b.status = 'APPROVED')) "
            + "order by h.ratingAverage desc nulls last, h.ratingCount desc, h.name")
    Page<Host> findListed(Pageable page);

    /** The directory for one town. (A separate query: a null town would reach lower() untyped.) */
    @Query("select h from Host h where (exists (select 1 from RentalVehicle v where v.hostId = h.id and v.status = 'APPROVED') "
            + "or exists (select 1 from TripBus b where b.hostId = h.id and b.status = 'APPROVED')) "
            + "and lower(h.city) = lower(:city) order by h.ratingAverage desc nulls last, h.ratingCount desc, h.name")
    Page<Host> findListedIn(String city, Pageable page);
}
