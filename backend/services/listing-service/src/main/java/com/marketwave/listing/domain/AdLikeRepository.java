package com.marketwave.listing.domain;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface AdLikeRepository extends JpaRepository<AdLike, AdLike.Key> {

    @Query("select l from AdLike l where l.id.userId = :userId order by l.createdAt desc")
    List<AdLike> findByUser(UUID userId, Pageable page);

    @Query("select l.id.adId from AdLike l where l.id.userId = :userId and l.id.adId in :adIds")
    Set<UUID> findLikedAmong(UUID userId, Collection<UUID> adIds);
}
