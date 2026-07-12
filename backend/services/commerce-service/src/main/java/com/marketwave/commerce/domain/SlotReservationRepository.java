package com.marketwave.commerce.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SlotReservationRepository extends JpaRepository<SlotReservation, UUID> {

    /** The ad's open reservation: held, or waiting for payment. At most one (unique index). */
    @Query("""
            select r from SlotReservation r
            where r.adId = :adId and r.status in (
                com.marketwave.commerce.domain.SlotReservation.Status.RESERVED,
                com.marketwave.commerce.domain.SlotReservation.Status.REJECTED)
            """)
    Optional<SlotReservation> findOpen(UUID adId);

    @Query("""
            select count(r) from SlotReservation r
            where r.userId = :userId and r.categoryId = :categoryId and r.period = :month
              and r.source = com.marketwave.commerce.domain.SlotReservation.Source.FREE
              and r.status in (
                com.marketwave.commerce.domain.SlotReservation.Status.RESERVED,
                com.marketwave.commerce.domain.SlotReservation.Status.CONSUMED)
            """)
    long countFreeUsed(UUID userId, int categoryId, LocalDate month);

    /** Ads waiting for a paid slot, oldest first: they are served first when credits arrive. */
    @Query("""
            select r from SlotReservation r
            where r.userId = :userId and r.categoryId = :categoryId
              and r.status = com.marketwave.commerce.domain.SlotReservation.Status.REJECTED
            order by r.updatedAt
            """)
    List<SlotReservation> findWaiting(UUID userId, int categoryId);

    @Query("""
            select r from SlotReservation r
            where r.userId = :userId and r.status = com.marketwave.commerce.domain.SlotReservation.Status.REJECTED
            order by r.updatedAt
            """)
    List<SlotReservation> findAllWaiting(UUID userId);

    @Query("""
            select r.categoryId as categoryId, count(r) as used from SlotReservation r
            where r.userId = :userId and r.period = :month
              and r.source = com.marketwave.commerce.domain.SlotReservation.Source.FREE
              and r.status in (
                com.marketwave.commerce.domain.SlotReservation.Status.RESERVED,
                com.marketwave.commerce.domain.SlotReservation.Status.CONSUMED)
            group by r.categoryId
            """)
    List<FreeUsage> freeUsageByCategory(UUID userId, LocalDate month);

    interface FreeUsage {
        int getCategoryId();

        long getUsed();
    }
}
