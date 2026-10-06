package com.marketwave.commerce.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface PreorderRepository extends JpaRepository<Preorder, UUID> {

    Optional<Preorder> findByBuyerIdAndIdempotencyKey(UUID buyerId, String idempotencyKey);

    Optional<Preorder> findFirstByAdIdAndBuyerIdAndStatus(UUID adId, UUID buyerId, PreorderStatus status);

    List<Preorder> findByBuyerIdOrderByCreatedAtDesc(UUID buyerId, Limit limit);

    /** An ad's registrations, first come first. */
    List<Preorder> findByAdIdOrderByCreatedAtAsc(UUID adId);

    List<Preorder> findByAdIdAndStatusIn(UUID adId, Collection<PreorderStatus> statuses);

    List<Preorder> findByAdIdAndIdIn(UUID adId, Collection<UUID> ids);

    List<Preorder> findBySellerIdAndStatusIn(UUID sellerId, Collection<PreorderStatus> statuses);

    long countByAdIdAndStatusIn(UUID adId, Collection<PreorderStatus> statuses);

    /** The stages people of this ad are at: those can't be removed. */
    @Query("select distinct p.stageKey from Preorder p where p.adId = :adId and p.status in :statuses")
    Set<String> stagesInUse(UUID adId, Collection<PreorderStatus> statuses);
}
