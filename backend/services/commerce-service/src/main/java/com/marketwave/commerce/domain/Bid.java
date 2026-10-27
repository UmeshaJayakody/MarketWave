package com.marketwave.commerce.domain;

import com.marketwave.commons.core.id.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One bid, never changed once placed. */
@Entity
@Table(name = "bids")
public class Bid implements Persistable<UUID> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "auction_id", nullable = false, updatable = false)
    private UUID auctionId;

    @Column(name = "bidder_id", nullable = false, updatable = false)
    private UUID bidderId;

    @Column(name = "bidder_name", nullable = false, updatable = false)
    private String bidderName;

    @Column(name = "amount", nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "client_bid_id", nullable = false, updatable = false)
    private UUID clientBidId;

    @Column(name = "placed_at", nullable = false, updatable = false)
    private Instant placedAt;

    @Transient
    private boolean stored;

    protected Bid() {
    }

    Bid(UUID auctionId, UUID bidderId, String bidderName, BigDecimal amount, UUID clientBidId, Instant placedAt) {
        this.id = UuidV7.generate();
        this.auctionId = auctionId;
        this.bidderId = bidderId;
        this.bidderName = bidderName;
        this.amount = amount;
        this.clientBidId = clientBidId;
        this.placedAt = placedAt;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        stored = true;
    }

    @Override
    public boolean isNew() {
        return !stored;
    }

    @Override
    public UUID getId() { return id; }
    public UUID getAuctionId() { return auctionId; }
    public UUID getBidderId() { return bidderId; }
    public String getBidderName() { return bidderName; }
    public BigDecimal getAmount() { return amount; }
    public UUID getClientBidId() { return clientBidId; }
    public Instant getPlacedAt() { return placedAt; }
}
