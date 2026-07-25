package com.marketwave.commerce.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PreorderRepository extends JpaRepository<Preorder, UUID> {

    Optional<Preorder> findByBuyerIdAndIdempotencyKey(UUID buyerId, String idempotencyKey);

    Optional<Preorder> findFirstByAdIdAndBuyerIdAndStatusIn(UUID adId, UUID buyerId, Collection<PreorderStatus> statuses);

    List<Preorder> findByBuyerIdOrderByCreatedAtDesc(UUID buyerId, Limit limit);

    List<Preorder> findBySellerIdOrderByCreatedAtDesc(UUID sellerId, Limit limit);

    List<Preorder> findBySellerIdAndStatusOrderByCreatedAtDesc(UUID sellerId, PreorderStatus status, Limit limit);

    long countBySellerIdAndStatus(UUID sellerId, PreorderStatus status);
}
