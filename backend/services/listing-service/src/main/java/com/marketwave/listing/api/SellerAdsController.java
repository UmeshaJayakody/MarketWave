package com.marketwave.listing.api;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.listing.api.dto.ListingRequests;
import com.marketwave.listing.application.AdViews.AdCard;
import com.marketwave.listing.application.AdViews.OwnerAd;
import com.marketwave.listing.application.EngagementService;
import com.marketwave.listing.application.AdSubmission;
import com.marketwave.listing.application.ListingCommands;
import com.marketwave.listing.application.ListingQueries;
import com.marketwave.listing.domain.AdStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * The seller's own ads. Responses carry an {@code ETag} with the ad's version; sending it
 * back as {@code If-Match} on PUT makes concurrent edits (two tabs, two dealer staff)
 * fail with 409 instead of overwriting each other.
 */
@RestController
@RequestMapping("/api/v1/ads")
@Validated
@Tag(name = "Ads (seller)")
public class SellerAdsController {

    private final ListingCommands commands;
    private final AdSubmission submission;
    private final ListingQueries queries;
    private final EngagementService engagement;

    public SellerAdsController(ListingCommands commands, AdSubmission submission, ListingQueries queries,
                               EngagementService engagement) {
        this.commands = commands;
        this.submission = submission;
        this.queries = queries;
        this.engagement = engagement;
    }

    @GetMapping("/mine")
    @Operation(summary = "My ads, newest first, optionally filtered by status")
    CursorPage<OwnerAd> mine(AuthenticatedUser user,
                             @RequestParam(required = false) AdStatus status,
                             @RequestParam(required = false) String cursor,
                             @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limit) {
        return queries.mine(user, status, cursor, limit);
    }

    @GetMapping("/liked")
    @Operation(summary = "Ads I saved")
    List<AdCard> liked(AuthenticatedUser user, @RequestParam(defaultValue = "60") @Min(1) @Max(200) int limit) {
        return queries.liked(user, limit);
    }

    @GetMapping("/{adId}/manage")
    @Operation(summary = "An ad as its owner sees it (any status)")
    ResponseEntity<OwnerAd> manage(AuthenticatedUser user, @PathVariable UUID adId) {
        return withVersion(HttpStatus.OK, queries.owned(user, adId));
    }

    @PostMapping
    @Operation(summary = "Create a draft ad")
    ResponseEntity<OwnerAd> create(AuthenticatedUser user, @Valid @RequestBody ListingRequests.SaveAd body) {
        return withVersion(HttpStatus.CREATED, commands.create(user, body.toContent(), body.storeId()));
    }

    @PutMapping("/{adId}")
    @Operation(summary = "Save changes", description = "Send the ETag as If-Match to detect concurrent edits.")
    ResponseEntity<OwnerAd> update(AuthenticatedUser user, @PathVariable UUID adId,
                                   @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
                                   @Valid @RequestBody ListingRequests.SaveAd body) {
        return withVersion(HttpStatus.OK, commands.update(user, adId, body.toContent(), parseVersion(ifMatch)));
    }

    @PostMapping("/{adId}/submit")
    @Operation(summary = "Submit for publishing (or renew an expired ad)")
    ResponseEntity<OwnerAd> submit(AuthenticatedUser user, @PathVariable UUID adId) {
        return withVersion(HttpStatus.OK, submission.submit(user, adId));
    }

    @PostMapping("/{adId}/withdraw")
    ResponseEntity<OwnerAd> withdraw(AuthenticatedUser user, @PathVariable UUID adId) {
        return withVersion(HttpStatus.OK, commands.withdraw(user, adId));
    }

    @PostMapping("/{adId}/pause")
    ResponseEntity<OwnerAd> pause(AuthenticatedUser user, @PathVariable UUID adId) {
        return withVersion(HttpStatus.OK, commands.pause(user, adId));
    }

    @PostMapping("/{adId}/reactivate")
    ResponseEntity<OwnerAd> reactivate(AuthenticatedUser user, @PathVariable UUID adId) {
        return withVersion(HttpStatus.OK, commands.reactivate(user, adId));
    }

    @PostMapping("/{adId}/sold")
    ResponseEntity<OwnerAd> sold(AuthenticatedUser user, @PathVariable UUID adId) {
        return withVersion(HttpStatus.OK, commands.markSold(user, adId));
    }

    @DeleteMapping("/{adId}")
    ResponseEntity<Void> delete(AuthenticatedUser user, @PathVariable UUID adId) {
        commands.delete(user, adId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{adId}/like")
    @Operation(summary = "Save an ad (idempotent)")
    EngagementService.LikeState like(AuthenticatedUser user, @PathVariable UUID adId) {
        return engagement.like(user, adId);
    }

    @DeleteMapping("/{adId}/like")
    EngagementService.LikeState unlike(AuthenticatedUser user, @PathVariable UUID adId) {
        return engagement.unlike(user, adId);
    }

    @PostMapping("/{adId}/reports")
    @Operation(summary = "Report an ad to the moderators")
    ResponseEntity<Void> report(AuthenticatedUser user, @PathVariable UUID adId,
                                @Valid @RequestBody ListingRequests.Report body) {
        engagement.report(user, adId, body.reason(), body.details());
        return ResponseEntity.accepted().build();
    }

    private static ResponseEntity<OwnerAd> withVersion(HttpStatus status, OwnerAd ad) {
        return ResponseEntity.status(status).eTag("\"" + ad.version() + "\"").body(ad);
    }

    /** {@code "3"} or {@code W/"3"} becomes 3; no header means "save regardless". */
    static Long parseVersion(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank() || ifMatch.equals("*")) {
            return null;
        }
        String value = ifMatch.replace("W/", "").replace("\"", "").trim();
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new BadRequestException("INVALID_IF_MATCH", "If-Match must be the ETag from a previous response");
        }
    }
}
