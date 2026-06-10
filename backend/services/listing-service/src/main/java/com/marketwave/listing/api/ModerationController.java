package com.marketwave.listing.api;

import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.listing.api.dto.ListingRequests;
import com.marketwave.listing.application.AdViews.OwnerAd;
import com.marketwave.listing.application.ModerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/moderation")
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
@Validated
@Tag(name = "Moderation")
public class ModerationController {

    private final ModerationService moderation;

    public ModerationController(ModerationService moderation) {
        this.moderation = moderation;
    }

    @GetMapping("/ads")
    @Operation(summary = "Ads waiting for review, oldest first, with automatic findings and open reports")
    CursorPage<ModerationService.QueueItem> queue(@RequestParam(required = false) String cursor,
                                                  @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limit) {
        return moderation.queue(cursor, limit);
    }

    @PostMapping("/ads/{adId}/approve")
    OwnerAd approve(AuthenticatedUser moderator, @PathVariable UUID adId) {
        return moderation.approve(moderator.id(), adId);
    }

    @PostMapping("/ads/{adId}/reject")
    OwnerAd reject(AuthenticatedUser moderator, @PathVariable UUID adId, @Valid @RequestBody ListingRequests.Reason body) {
        return moderation.reject(moderator.id(), adId, body.reason());
    }

    @PostMapping("/ads/{adId}/remove")
    @Operation(summary = "Take down any ad (scams, policy violations)")
    OwnerAd remove(AuthenticatedUser moderator, @PathVariable UUID adId, @Valid @RequestBody ListingRequests.Reason body) {
        return moderation.remove(moderator.id(), adId, body.reason());
    }

    @GetMapping("/reports")
    List<ModerationService.ReportView> reports(@RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return moderation.openReports(limit);
    }

    @PostMapping("/reports/{reportId}/close")
    ResponseEntity<Void> closeReport(AuthenticatedUser moderator, @PathVariable UUID reportId,
                                     @Valid @RequestBody ListingRequests.CloseReport body) {
        moderation.closeReport(moderator.id(), reportId, body.actionTaken(), body.resolution());
        return ResponseEntity.noContent().build();
    }
}
