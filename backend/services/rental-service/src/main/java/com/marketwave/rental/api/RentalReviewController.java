package com.marketwave.rental.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.RentalViews.ReviewPage;
import com.marketwave.rental.application.RentalViews.ReviewView;
import com.marketwave.rental.application.ReviewService;
import com.marketwave.rental.domain.ReviewReport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/v1/rentals")
@Tag(name = "Rental reviews")
public class RentalReviewController {

    public record ReplyRequest(@Size(max = 1000) String text) {
    }

    public record ReportRequest(ReviewReport.Reason reason, @Size(max = 500) String note) {
    }

    private final ReviewService reviews;

    public RentalReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    @GetMapping("/vehicles/{slug}/reviews")
    @Operation(summary = "A vehicle's reviews, newest first")
    ReviewPage page(@PathVariable String slug, @RequestParam(defaultValue = "0") int page,
                    Optional<AuthenticatedUser> viewer) {
        return reviews.page(slug, page, viewer.orElse(null));
    }

    @PutMapping("/reviews/{reviewId}/reply")
    @Operation(summary = "The owner's reply under a review; empty removes it")
    ReviewView reply(AuthenticatedUser owner, @PathVariable UUID reviewId, @Valid @RequestBody ReplyRequest body) {
        return reviews.reply(owner, reviewId, body.text());
    }

    @PostMapping("/reviews/{reviewId}/report")
    @Operation(summary = "Report a review to the moderators")
    ResponseEntity<Void> report(AuthenticatedUser reporter, @PathVariable UUID reviewId, @Valid @RequestBody ReportRequest body) {
        reviews.report(reporter, reviewId, body.reason(), body.note());
        return ResponseEntity.accepted().build();
    }
}
