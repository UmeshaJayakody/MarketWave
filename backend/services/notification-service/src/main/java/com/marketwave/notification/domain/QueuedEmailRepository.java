package com.marketwave.notification.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface QueuedEmailRepository extends JpaRepository<QueuedEmail, UUID> {

    @Query("""
            select e from QueuedEmail e
            where e.status = com.marketwave.notification.domain.QueuedEmail.Status.PENDING
              and e.delivery = com.marketwave.notification.domain.QueuedEmail.Delivery.IMMEDIATE
              and e.sendAfter <= :now
            order by e.sendAfter
            """)
    List<QueuedEmail> findDueImmediate(Instant now, Limit limit);

    /** People with a digest due: their oldest pending digest item has waited long enough. */
    @Query("""
            select distinct e.userId from QueuedEmail e
            where e.status = com.marketwave.notification.domain.QueuedEmail.Status.PENDING
              and e.delivery = com.marketwave.notification.domain.QueuedEmail.Delivery.DIGEST
              and e.sendAfter <= :now
            """)
    List<UUID> findUsersWithDueDigest(Instant now, Limit limit);

    /** All of one person's pending digest items, due or not: they go out in the same email. */
    @Query("""
            select e from QueuedEmail e
            where e.userId = :userId
              and e.status = com.marketwave.notification.domain.QueuedEmail.Status.PENDING
              and e.delivery = com.marketwave.notification.domain.QueuedEmail.Delivery.DIGEST
            order by e.createdAt
            """)
    List<QueuedEmail> findPendingDigest(UUID userId);

    boolean existsByUserIdAndThrottleKeyAndCreatedAtAfter(UUID userId, String throttleKey, Instant after);
}
