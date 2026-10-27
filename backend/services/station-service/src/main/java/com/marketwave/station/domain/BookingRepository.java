package com.marketwave.station.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    Optional<Booking> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);

    Optional<Booking> findByIdAndStationId(UUID id, UUID stationId);

    long countByStationIdAndStartsAtAndStatus(UUID stationId, Instant startsAt, Booking.Status status);

    boolean existsByStationIdAndCustomerIdAndStartsAtAndStatusIn(UUID stationId, UUID customerId, Instant startsAt,
                                                                Collection<Booking.Status> statuses);

    /** Accepted bookings per start time in a window: [startsAt, count] rows. */
    @Query("select b.startsAt, count(b) from Booking b where b.stationId = :stationId and b.status = 'ACCEPTED' "
            + "and b.startsAt >= :from and b.startsAt < :to group by b.startsAt")
    List<Object[]> countAcceptedBetween(UUID stationId, Instant from, Instant to);

    @Query("select b from Booking b where b.stationId = :stationId and b.status in :statuses and b.startsAt >= :from "
            + "order by b.startsAt")
    List<Booking> findForStation(UUID stationId, Collection<Booking.Status> statuses, Instant from, Limit limit);

    List<Booking> findByCustomerIdOrderByStartsAtDesc(UUID customerId, Limit limit);
}
