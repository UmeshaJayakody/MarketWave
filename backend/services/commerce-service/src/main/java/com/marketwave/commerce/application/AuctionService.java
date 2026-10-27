package com.marketwave.commerce.application;

import com.marketwave.commerce.application.port.ListingDirectory;
import com.marketwave.commerce.domain.Auction;
import com.marketwave.commerce.domain.AuctionRepository;
import com.marketwave.commerce.domain.Bid;
import com.marketwave.commerce.domain.BidRepository;
import com.marketwave.commerce.domain.event.AuctionEnded;
import com.marketwave.commerce.domain.event.BidPlaced;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Auctions on live ads. Bidding uses optimistic locking: each bid reads the auction, checks it
 * against the current price and writes it back under the row's version. When two bids race,
 * the second write fails, and that bid is retried against the new price (where it may now be
 * too low) instead of both being accepted.
 */
@Service
public class AuctionService {

    public record BidView(BigDecimal amount, String bidder, boolean mine, Instant placedAt) {
    }

    /**
     * One auction as a viewer sees it: bidders' names are shortened ("N***l") for privacy, and
     * the reserve price itself stays secret (only whether it has been met).
     */
    public record AuctionView(UUID id, UUID adId, String title, String slug, String imageUrl, String currency,
                              BigDecimal startPrice, BigDecimal minIncrement, boolean hasReserve, boolean reserveMet,
                              Instant startsAt, Instant endsAt, Auction.Phase phase, BigDecimal currentPrice,
                              int bidCount, String leader, boolean youLead, boolean youSell, BigDecimal minimumBid,
                              Auction.Outcome outcome, List<BidView> bids) {
    }

    public record Placed(BidView bid, AuctionView auction, boolean created) {
    }

    public record NewAuction(UUID adId, BigDecimal startPrice, BigDecimal reservePrice, BigDecimal minIncrement,
                             Instant startsAt, Duration duration) {
    }

    private static final Logger log = LoggerFactory.getLogger(AuctionService.class);
    private static final int BID_ATTEMPTS = 3;

    private final AuctionRepository auctions;
    private final BidRepository bids;
    private final ListingDirectory listings;
    private final DomainEventPublisher events;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final TransactionTemplate readOnly;

    public AuctionService(AuctionRepository auctions, BidRepository bids, ListingDirectory listings,
                          DomainEventPublisher events, Clock clock, PlatformTransactionManager transactionManager) {
        this.auctions = auctions;
        this.bids = bids;
        this.listings = listings;
        this.events = events;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
    }

    /** A seller auctions one of their live ads. */
    public AuctionView create(AuthenticatedUser seller, NewAuction request) {
        ListingDirectory.Listing listing = listings.find(request.adId())
                .filter(ListingDirectory.Listing::live)
                .orElseThrow(() -> new NotFoundException("Live ad", request.adId()));
        if (!listing.ownerId().equals(seller.id())) {
            throw new ForbiddenException("NOT_YOUR_AD", "You can only auction your own ads");
        }
        Instant now = clock.instant();
        Instant startsAt = request.startsAt() == null ? now : request.startsAt();
        Auction auction = new Auction(new Auction.Listing(listing.adId(), listing.title(), listing.slug(), listing.imageUrl(),
                listing.currency() == null ? "LKR" : listing.currency()), seller.id(), request.startPrice(),
                request.reservePrice(), request.minIncrement(), startsAt, startsAt.plus(request.duration()), now);
        try {
            tx.executeWithoutResult(status -> auctions.saveAndFlush(auction));
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("AUCTION_EXISTS", "This ad already has an auction running");
        }
        return view(auction, List.of(), seller.id());
    }

    /**
     * Places a bid. {@code clientBidId} makes it idempotent (a retried request returns the
     * original bid); a version conflict with a simultaneous bid is retried a few times.
     */
    public Placed bid(AuthenticatedUser bidder, UUID auctionId, BigDecimal amount, UUID clientBidId) {
        if (!bidder.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address to bid");
        }
        Optional<Bid> earlier = readOnly.execute(status -> bids.findByBidderIdAndClientBidId(bidder.id(), clientBidId));
        if (earlier.isPresent()) {
            if (!earlier.get().getAuctionId().equals(auctionId)) {
                throw new ConflictException("CLIENT_BID_ID_REUSED", "This bid ID was already used on another auction");
            }
            return new Placed(bidView(earlier.get(), bidder.id()), get(auctionId, Optional.of(bidder)), false);
        }
        for (int attempt = 1; ; attempt++) {
            try {
                Bid bid = tx.execute(status -> placeOnce(bidder, auctionId, amount, clientBidId));
                return new Placed(bidView(bid, bidder.id()), get(auctionId, Optional.of(bidder)), true);
            } catch (OptimisticLockingFailureException e) {
                log.debug("Bid on {} lost a race (attempt {}); retrying against the new price", auctionId, attempt);
                if (attempt == BID_ATTEMPTS) {
                    throw new ConflictException("BID_CONFLICT", "Someone else bid at the same moment. Check the new price and try again.");
                }
            }
        }
    }

    private Bid placeOnce(AuthenticatedUser bidder, UUID auctionId, BigDecimal amount, UUID clientBidId) {
        Auction auction = auctions.findById(auctionId).orElseThrow(() -> new NotFoundException("Auction", auctionId));
        boolean live = listings.find(auction.getAdId()).map(ListingDirectory.Listing::live).orElse(false);
        if (!live) {
            throw new BusinessRuleException("AD_NOT_AVAILABLE", "This vehicle is no longer for sale");
        }
        UUID previousLeader = auction.getLeaderId();
        Bid bid = auction.placeBid(bidder.id(), name(bidder), amount, clientBidId, clock.instant());
        bids.save(bid);
        auctions.saveAndFlush(auction); // the version check happens here
        events.publish(Topics.COMMERCE_EVENTS, new BidPlaced(auction.getId(), auction.getAdId(), auction.getTitle(),
                auction.getSlug(), bid.getId(), bidder.id(), mask(bid.getBidderName()), bid.getAmount(),
                auction.getCurrency(), auction.getBidCount(), auction.getEndsAt(), previousLeader, auction.getSellerId()));
        return bid;
    }

    public AuctionView cancel(AuthenticatedUser seller, UUID auctionId) {
        return tx.execute(status -> {
            Auction auction = auctions.findById(auctionId).orElseThrow(() -> new NotFoundException("Auction", auctionId));
            auction.cancel(seller.id(), clock.instant());
            return view(auction, List.of(), seller.id());
        });
    }

    /** Closes every auction whose time is up. Runs on one instance at a time (leader-elected schedule). */
    public int closeDue() {
        List<UUID> due = readOnly.execute(status -> auctions.findDue(clock.instant(), Limit.of(100)).stream()
                .map(Auction::getId).toList());
        int closed = 0;
        for (UUID id : due) {
            try {
                Boolean done = tx.execute(status -> {
                    Auction auction = auctions.findById(id).orElseThrow();
                    if (!auction.close(clock.instant())) {
                        return false;
                    }
                    auctions.saveAndFlush(auction);
                    events.publish(Topics.COMMERCE_EVENTS, new AuctionEnded(auction.getId(), auction.getAdId(),
                            auction.getTitle(), auction.getSlug(), auction.getSellerId(), auction.winnerId(),
                            auction.getCurrentPrice(), auction.getCurrency(), auction.getOutcome().name(),
                            auction.getBidCount()));
                    return true;
                });
                closed += Boolean.TRUE.equals(done) ? 1 : 0;
            } catch (OptimisticLockingFailureException e) {
                // A last-second bid moved the end; the next run looks again.
                log.debug("Auction {} changed while closing; will retry", id);
            }
        }
        return closed;
    }

    public AuctionView get(UUID auctionId, Optional<AuthenticatedUser> viewer) {
        return readOnly.execute(status -> {
            Auction auction = auctions.findById(auctionId).orElseThrow(() -> new NotFoundException("Auction", auctionId));
            return view(auction, bids.findByAuctionIdOrderByAmountDesc(auctionId, Limit.of(20)),
                    viewer.map(AuthenticatedUser::id).orElse(null));
        });
    }

    /** The ad's current (or last) auction. */
    public Optional<AuctionView> forAd(UUID adId, Optional<AuthenticatedUser> viewer) {
        return readOnly.execute(status -> auctions.findFirstByAdIdOrderByCreatedAtDesc(adId)
                .map(auction -> view(auction, bids.findByAuctionIdOrderByAmountDesc(auction.getId(), Limit.of(20)),
                        viewer.map(AuthenticatedUser::id).orElse(null))));
    }

    public List<AuctionView> live() {
        return readOnly.execute(status -> auctions.findLive(clock.instant(), Limit.of(48)).stream()
                .map(auction -> view(auction, List.of(), null)).toList());
    }

    public List<AuctionView> mine(AuthenticatedUser seller) {
        return readOnly.execute(status -> auctions.findBySellerIdOrderByCreatedAtDesc(seller.id(), Limit.of(50)).stream()
                .map(auction -> view(auction, List.of(), seller.id())).toList());
    }

    private AuctionView view(Auction auction, List<Bid> recent, UUID viewerId) {
        Instant now = clock.instant();
        boolean youLead = viewerId != null && viewerId.equals(auction.getLeaderId());
        return new AuctionView(auction.getId(), auction.getAdId(), auction.getTitle(), auction.getSlug(), auction.getImageUrl(),
                auction.getCurrency(), auction.getStartPrice(), auction.getMinIncrement(), auction.getReservePrice() != null,
                auction.reserveMet(), auction.getStartsAt(), auction.getEndsAt(), auction.phase(now), auction.getCurrentPrice(),
                auction.getBidCount(), youLead ? "You" : mask(auction.getLeaderName()), youLead,
                viewerId != null && viewerId.equals(auction.getSellerId()), auction.minimumBid(), auction.getOutcome(),
                recent.stream().map(bid -> bidView(bid, viewerId)).toList());
    }

    private static BidView bidView(Bid bid, UUID viewerId) {
        boolean mine = bid.getBidderId().equals(viewerId);
        return new BidView(bid.getAmount(), mine ? "You" : mask(bid.getBidderName()), mine, bid.getPlacedAt());
    }

    /** "Nimal Perera" -> "N***l": enough to tell bidders apart, not enough to identify them. */
    static String mask(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String first = name.strip().split("\\s+")[0];
        return first.length() <= 2 ? first.charAt(0) + "***" : first.charAt(0) + "***" + first.charAt(first.length() - 1);
    }

    private static String name(AuthenticatedUser user) {
        String name = user.displayName() == null || user.displayName().isBlank() ? "Bidder" : user.displayName().strip();
        return name.length() <= 80 ? name : name.substring(0, 80);
    }
}
