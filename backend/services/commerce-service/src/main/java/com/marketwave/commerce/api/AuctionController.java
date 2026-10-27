package com.marketwave.commerce.api;

import com.marketwave.commerce.application.AuctionService;
import com.marketwave.commerce.application.AuctionService.AuctionView;
import com.marketwave.commerce.application.AuctionService.NewAuction;
import com.marketwave.commerce.application.AuctionService.Placed;
import com.marketwave.commons.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Auctions: public to watch, signed in to bid or to auction your own ad. */
@RestController
@RequestMapping("/api/v1/auctions")
@Tag(name = "Auctions")
public class AuctionController {

    private final AuctionService auctions;

    public AuctionController(AuctionService auctions) {
        this.auctions = auctions;
    }

    /** @param durationMinutes from 5 minutes to 14 days */
    public record CreateRequest(@NotNull UUID adId, @NotNull @DecimalMin("1") BigDecimal startPrice,
                                @DecimalMin("1") BigDecimal reservePrice, @NotNull @DecimalMin("1") BigDecimal minIncrement,
                                Instant startsAt, @Min(5) @Max(20_160) int durationMinutes) {
    }

    public record BidRequest(@NotNull @DecimalMin("1") BigDecimal amount, @NotNull UUID clientBidId) {
    }

    @PostMapping
    @Operation(summary = "Auction one of your live ads")
    ResponseEntity<AuctionView> create(AuthenticatedUser user, @Valid @RequestBody CreateRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(auctions.create(user, new NewAuction(body.adId(),
                body.startPrice(), body.reservePrice(), body.minIncrement(), body.startsAt(),
                Duration.ofMinutes(body.durationMinutes()))));
    }

    @GetMapping
    List<AuctionView> live() {
        return auctions.live();
    }

    @GetMapping("/mine")
    List<AuctionView> mine(AuthenticatedUser user) {
        return auctions.mine(user);
    }

    @GetMapping("/{auctionId}")
    AuctionView get(Optional<AuthenticatedUser> user, @PathVariable UUID auctionId) {
        return auctions.get(auctionId, user);
    }

    /** 204 when the ad has never been auctioned. */
    @GetMapping("/by-ad/{adId}")
    ResponseEntity<AuctionView> forAd(Optional<AuthenticatedUser> user, @PathVariable UUID adId) {
        return auctions.forAd(adId, user).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/{auctionId}/bids")
    @Operation(summary = "Bid; resending the same clientBidId returns the original bid (200)")
    ResponseEntity<Placed> bid(AuthenticatedUser user, @PathVariable UUID auctionId, @Valid @RequestBody BidRequest body) {
        Placed placed = auctions.bid(user, auctionId, body.amount(), body.clientBidId());
        return ResponseEntity.status(placed.created() ? HttpStatus.CREATED : HttpStatus.OK).body(placed);
    }

    @PostMapping("/{auctionId}/cancel")
    AuctionView cancel(AuthenticatedUser user, @PathVariable UUID auctionId) {
        return auctions.cancel(user, auctionId);
    }
}
