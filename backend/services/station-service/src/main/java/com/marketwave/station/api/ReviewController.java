package com.marketwave.station.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.station.application.ReviewService;
import com.marketwave.station.application.StationViews.ReviewPage;
import com.marketwave.station.application.StationViews.ReviewView;
import com.marketwave.station.domain.ReviewReport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/stations")
@Tag(name = "Station reviews")
public class ReviewController {

    public record ReviewRequest(@Min(1) @Max(5) int rating, @Size(max = 1000) String comment) {
    }

    public record ReplyRequest(@Size(max = 1000) String text) {
    }

    public record ReportRequest(ReviewReport.Reason reason, @Size(max = 500) String note) {
    }

    private final ReviewService reviews;

    public ReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    @GetMapping("/{slug}/reviews")
    @Operation(summary = "A station's reviews, newest first, with the viewer's own")
    ReviewPage page(@PathVariable String slug, @RequestParam(defaultValue = "0") int page,
                    Optional<AuthenticatedUser> viewer) {
        return reviews.page(slug, page, viewer.orElse(null));
    }

    @PutMapping("/{id}/reviews/mine")
    @Operation(summary = "Write your review of a station, or change it")
    ReviewView write(AuthenticatedUser author, @PathVariable UUID id, @Valid @RequestBody ReviewRequest body) {
        return reviews.write(author, id, body.rating(), body.comment());
    }

    @DeleteMapping("/{id}/reviews/mine")
    ResponseEntity<Void> delete(AuthenticatedUser author, @PathVariable UUID id) {
        reviews.deleteMine(author, id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/reviews/{reviewId}/reply")
    @Operation(summary = "The owner's reply under a review; empty removes it")
    ReviewView reply(AuthenticatedUser owner, @PathVariable UUID id, @PathVariable UUID reviewId,
                     @Valid @RequestBody ReplyRequest body) {
        return reviews.reply(owner, id, reviewId, body.text());
    }

    @PostMapping("/reviews/{reviewId}/report")
    @Operation(summary = "Report a review to the moderators")
    ResponseEntity<Void> report(AuthenticatedUser reporter, @PathVariable UUID reviewId,
                                @Valid @RequestBody ReportRequest body) {
        reviews.report(reporter, reviewId, body.reason(), body.note());
        return ResponseEntity.accepted().build();
    }
}
