package com.marketwave.commerce.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * An auction for one ad (State pattern over {@link Status}, with the live phase derived from
 * the clock). Bids are checked against the current state and change it in place; the entity's
 * version makes two bids that read the same price conflict, so the service retries the loser
 * against the new price instead of letting both win.
 */
@Entity
@Table(name = "auctions")
public class Auction extends BaseEntity {

    public enum Status { OPEN, ENDED, CANCELLED }

    public enum Phase { UPCOMING, LIVE, ENDED, CANCELLED }

    public enum Outcome { SOLD, RESERVE_NOT_MET, NO_BIDS }

    /** A bid this close to the end pushes the end back, so nobody wins by bidding in the last second. */
    public static final Duration ANTI_SNIPING = Duration.ofMinutes(2);
    public static final Duration SHORTEST = Duration.ofMinutes(5);
    public static final Duration LONGEST = Duration.ofDays(14);

    public record Listing(UUID adId, String title, String slug, String imageUrl, String currency) {
    }

    @Column(name = "ad_id", nullable = false, updatable = false)
    private UUID adId;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "title", nullable = false, updatable = false)
    private String title;

    @Column(name = "slug", nullable = false, updatable = false)
    private String slug;

    @Column(name = "image_url", updatable = false)
    private String imageUrl;

    @Column(name = "currency", nullable = false, updatable = false)
    private String currency;

    @Column(name = "start_price", nullable = false, updatable = false)
    private BigDecimal startPrice;

    @Column(name = "reserve_price", updatable = false)
    private BigDecimal reservePrice;

    @Column(name = "min_increment", nullable = false, updatable = false)
    private BigDecimal minIncrement;

    @Column(name = "starts_at", nullable = false, updatable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "current_price")
    private BigDecimal currentPrice;

    @Column(name = "leader_id")
    private UUID leaderId;

    @Column(name = "leader_name")
    private String leaderName;

    @Column(name = "bid_count", nullable = false)
    private int bidCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome")
    private Outcome outcome;

    @Column(name = "ended_at")
    private Instant endedAt;

    protected Auction() {
    }

    public Auction(Listing listing, UUID sellerId, BigDecimal startPrice, BigDecimal reservePrice, BigDecimal minIncrement,
                   Instant startsAt, Instant endsAt, Instant now) {
        super(UuidV7.generate());
        if (startPrice == null || startPrice.signum() <= 0 || minIncrement == null || minIncrement.signum() <= 0) {
            throw new BadRequestException("INVALID_AUCTION", "The starting price and the minimum raise must be above zero");
        }
        if (reservePrice != null && reservePrice.compareTo(startPrice) < 0) {
            throw new BadRequestException("INVALID_AUCTION", "The reserve cannot be lower than the starting price");
        }
        if (startsAt.isBefore(now.minus(Duration.ofMinutes(1)))) {
            throw new BadRequestException("INVALID_AUCTION", "An auction cannot start in the past");
        }
        Duration length = Duration.between(startsAt, endsAt);
        if (length.compareTo(SHORTEST) < 0 || length.compareTo(LONGEST) > 0) {
            throw new BadRequestException("INVALID_AUCTION", "An auction runs between 5 minutes and 14 days");
        }
        this.adId = listing.adId();
        this.title = listing.title();
        this.slug = listing.slug();
        this.imageUrl = listing.imageUrl();
        this.currency = listing.currency();
        this.sellerId = sellerId;
        this.startPrice = startPrice;
        this.reservePrice = reservePrice;
        this.minIncrement = minIncrement;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.status = Status.OPEN;
    }

    public Phase phase(Instant now) {
        return switch (status) {
            case CANCELLED -> Phase.CANCELLED;
            case ENDED -> Phase.ENDED;
            case OPEN -> now.isBefore(startsAt) ? Phase.UPCOMING : now.isBefore(endsAt) ? Phase.LIVE : Phase.ENDED;
        };
    }

    /** The lowest bid that is accepted now: the starting price, then the current price plus the minimum raise. */
    public BigDecimal minimumBid() {
        return bidCount == 0 ? startPrice : currentPrice.add(minIncrement);
    }

    public boolean reserveMet() {
        return reservePrice == null || (currentPrice != null && currentPrice.compareTo(reservePrice) >= 0);
    }

    /**
     * Places a bid. Returns the bid, and moves the end back if it came in the last minutes.
     * The previous leader (to be told they were outbid) is read before calling.
     */
    public Bid placeBid(UUID bidderId, String bidderName, BigDecimal amount, UUID clientBidId, Instant now) {
        if (phase(now) != Phase.LIVE) {
            throw new BusinessRuleException("AUCTION_NOT_LIVE",
                    phase(now) == Phase.UPCOMING ? "Bidding has not started yet" : "Bidding has ended");
        }
        if (sellerId.equals(bidderId)) {
            throw new ForbiddenException("OWN_AUCTION", "You cannot bid on your own auction");
        }
        if (bidderId.equals(leaderId)) {
            throw new BusinessRuleException("ALREADY_LEADING", "You already have the highest bid");
        }
        BigDecimal minimum = minimumBid();
        if (amount == null || amount.compareTo(minimum) < 0) {
            throw new BusinessRuleException("BID_TOO_LOW", "Bids must be at least " + minimum.toPlainString() + " " + currency,
                    Map.of("minimumBid", minimum));
        }
        currentPrice = amount;
        leaderId = bidderId;
        leaderName = bidderName;
        bidCount++;
        if (Duration.between(now, endsAt).compareTo(ANTI_SNIPING) < 0) {
            endsAt = now.plus(ANTI_SNIPING);
        }
        return new Bid(getId(), bidderId, bidderName, amount, clientBidId, now);
    }

    /** Closes it once its time is up. Returns false when it is not due (or already closed). */
    public boolean close(Instant now) {
        if (status != Status.OPEN || now.isBefore(endsAt)) {
            return false;
        }
        status = Status.ENDED;
        endedAt = now;
        outcome = bidCount == 0 ? Outcome.NO_BIDS : reserveMet() ? Outcome.SOLD : Outcome.RESERVE_NOT_MET;
        return true;
    }

    /** The seller calls it off, only before anyone has bid. */
    public void cancel(UUID by, Instant now) {
        if (!Objects.equals(by, sellerId)) {
            throw new ForbiddenException("NOT_YOUR_AUCTION", "Only the seller can cancel this auction");
        }
        if (status != Status.OPEN || bidCount > 0) {
            throw new BusinessRuleException("CANNOT_CANCEL", "An auction can only be cancelled before the first bid");
        }
        status = Status.CANCELLED;
        endedAt = now;
    }

    /** The winner, if it sold. */
    public UUID winnerId() {
        return outcome == Outcome.SOLD ? leaderId : null;
    }

    public UUID getAdId() { return adId; }
    public UUID getSellerId() { return sellerId; }
    public String getTitle() { return title; }
    public String getSlug() { return slug; }
    public String getImageUrl() { return imageUrl; }
    public String getCurrency() { return currency; }
    public BigDecimal getStartPrice() { return startPrice; }
    public BigDecimal getReservePrice() { return reservePrice; }
    public BigDecimal getMinIncrement() { return minIncrement; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public Status getStatus() { return status; }
    public BigDecimal getCurrentPrice() { return currentPrice; }
    public UUID getLeaderId() { return leaderId; }
    public String getLeaderName() { return leaderName; }
    public int getBidCount() { return bidCount; }
    public Outcome getOutcome() { return outcome; }
    public Instant getEndedAt() { return endedAt; }
}
