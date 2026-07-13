package com.marketwave.listing.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VehicleAdRepository extends JpaRepository<VehicleAd, UUID>, JpaSpecificationExecutor<VehicleAd> {

    /** Loads the photos in the same query (avoids N+1 when rendering the ad page). */
    @EntityGraph(attributePaths = "media")
    Optional<VehicleAd> findWithMediaById(UUID id);

    @EntityGraph(attributePaths = "media")
    Optional<VehicleAd> findWithMediaBySlug(String slug);

    long countByOwnerIdAndStatusIn(UUID ownerId, Collection<AdStatus> statuses);

    @Query("""
            select count(a) > 0 from VehicleAd a
            where a.ownerId = :ownerId and a.id <> :excludeId and a.modelId = :modelId
              and a.manufactureYear = :year and a.price = :price
              and a.status in (com.marketwave.listing.domain.AdStatus.ACTIVE,
                               com.marketwave.listing.domain.AdStatus.PENDING_REVIEW,
                               com.marketwave.listing.domain.AdStatus.SUBMITTED)""")
    boolean existsSimilar(UUID ownerId, UUID excludeId, int modelId, int year, BigDecimal price);

    @Query("select a from VehicleAd a where a.status in :statuses and a.expiresAt <= :now")
    List<VehicleAd> findExpired(Collection<AdStatus> statuses, Instant now);

    List<VehicleAd> findByOwnerIdAndStatus(UUID ownerId, AdStatus status);

    /** Submitted ads still waiting for commerce-service's answer, oldest first. */
    List<VehicleAd> findByStatusAndSubmittedAtBeforeOrderBySubmittedAt(AdStatus status, Instant before, Limit limit);

    List<VehicleAd> findByOwnerIdAndStatusAndPausedBySystemTrue(UUID ownerId, AdStatus status);

    /** Atomic counter change in the database; the entity never writes like_count itself. */
    @Modifying
    @Query("update VehicleAd a set a.likeCount = a.likeCount + :delta where a.id = :adId")
    int changeLikeCount(UUID adId, int delta);

    @Modifying
    @Query("update VehicleAd a set a.viewCount = a.viewCount + :views where a.id = :adId")
    int addViews(UUID adId, int views);
}
