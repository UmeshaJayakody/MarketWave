package com.marketwave.commerce.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuctionRepository extends JpaRepository<Auction, UUID> {

    /** The ad's current auction, or the last one it had. */
    Optional<Auction> findFirstByAdIdOrderByCreatedAtDesc(UUID adId);

    @Query("""
            select a from Auction a
            where a.status = com.marketwave.commerce.domain.Auction.Status.OPEN and a.endsAt <= :now
            order by a.endsAt
            """)
    List<Auction> findDue(Instant now, Limit limit);

    /** Open now, ending soonest first. */
    @Query("""
            select a from Auction a
            where a.status = com.marketwave.commerce.domain.Auction.Status.OPEN and a.startsAt <= :now and a.endsAt > :now
            order by a.endsAt
            """)
    List<Auction> findLive(Instant now, Limit limit);

    List<Auction> findBySellerIdOrderByCreatedAtDesc(UUID sellerId, Limit limit);
}
