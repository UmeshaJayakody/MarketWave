package com.marketwave.commerce.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BidRepository extends JpaRepository<Bid, UUID> {

    Optional<Bid> findByBidderIdAndClientBidId(UUID bidderId, UUID clientBidId);

    List<Bid> findByAuctionIdOrderByAmountDesc(UUID auctionId, Limit limit);
}
