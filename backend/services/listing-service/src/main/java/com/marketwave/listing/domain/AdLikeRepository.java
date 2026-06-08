package com.marketwave.listing.domain;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface AdLikeRepository extends JpaRepository<AdLike, AdLike.Key> {

    @Query("select l from AdLike l where l.id.userId = :userId order by l.createdAt desc")
    List<AdLike> findByUser(UUID userId, Pageable page);

    @Query("select l.id.adId from AdLike l where l.id.userId = :userId and l.id.adId in :adIds")
    Set<UUID> findLikedAmong(UUID userId, Collection<UUID> adIds);

    /** 1 if this like is new, 0 if it already existed. Safe under concurrent double clicks. */
    @Modifying
    @Query(value = "INSERT INTO ad_likes (user_id, ad_id, created_at) VALUES (:userId, :adId, :at) ON CONFLICT DO NOTHING",
            nativeQuery = true)
    int insertIfAbsent(UUID userId, UUID adId, Instant at);

    @Modifying
    @Query("delete from AdLike l where l.id.userId = :userId and l.id.adId = :adId")
    int deleteByUserAndAd(UUID userId, UUID adId);
}
