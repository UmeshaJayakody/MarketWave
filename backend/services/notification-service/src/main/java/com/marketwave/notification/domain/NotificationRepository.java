package com.marketwave.notification.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByUserIdOrderByCreatedAtDescIdDesc(UUID userId, Limit limit);

    /** The page after a cursor: keyset on (createdAt, id), served by ix_notifications_feed. */
    @Query("""
            select n from Notification n
            where n.userId = :userId and (n.createdAt < :createdAt or (n.createdAt = :createdAt and n.id < :id))
            order by n.createdAt desc, n.id desc
            """)
    List<Notification> findPageAfter(UUID userId, Instant createdAt, UUID id, Limit limit);

    Optional<Notification> findByIdAndUserId(UUID id, UUID userId);

    long countByUserIdAndReadAtIsNull(UUID userId);

    boolean existsBySourceEventIdAndUserId(UUID sourceEventId, UUID userId);

    @Modifying
    @Query("update Notification n set n.readAt = :at, n.updatedAt = :at where n.userId = :userId and n.readAt is null")
    int markAllRead(UUID userId, Instant at);

    @Modifying
    @Query("delete from Notification n where n.createdAt < :before")
    int deleteCreatedBefore(Instant before);
}
