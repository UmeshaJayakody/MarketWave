package com.marketwave.search.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.search.application.CompareViews.CompareView;
import com.marketwave.search.application.CompareViews.PopularComparison;
import com.marketwave.search.application.CompareViews.WriteUpState;
import com.marketwave.search.application.ComparisonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Two listed vehicles side by side, and the AI's write-up of which is the better buy. */
@RestController
@RequestMapping("/api/v1/compare")
@Tag(name = "Compare")
public class CompareController {

    /** @param reason WRONG, MISLEADING, OFFENSIVE or OTHER */
    public record ReportRequest(@NotBlank String reason) {
    }

    private final ComparisonService comparisons;

    public CompareController(ComparisonService comparisons) {
        this.comparisons = comparisons;
    }

    @GetMapping("/popular")
    @Operation(summary = "The most viewed comparisons whose vehicles are both still for sale")
    List<PopularComparison> popular(@RequestParam(defaultValue = "6") int limit) {
        return comparisons.popular(limit);
    }

    @GetMapping("/{left}/{right}")
    @Operation(summary = "Two ads side by side: their facts, the differences, and where the AI write-up stands",
            description = "The facts are read live. Both must be the same kind of vehicle (DIFFERENT_TYPES otherwise).")
    CompareView compare(@PathVariable String left, @PathVariable String right) {
        return comparisons.compare(left, right);
    }

    @PostMapping("/{left}/{right}/write-up")
    @Operation(summary = "Start the AI write-up if it isn't written for these ads as they are now",
            description = "Anyone may ask; new write-ups are limited per visitor. Poll the comparison until it's READY.")
    WriteUpState start(@PathVariable String left, @PathVariable String right, HttpServletRequest request) {
        return comparisons.start(left, right, visitor(request));
    }

    @PostMapping("/{left}/{right}/report")
    @Operation(summary = "Report the write-up as wrong or misleading; after a few reports it's written again")
    ResponseEntity<Void> report(AuthenticatedUser user, @PathVariable String left, @PathVariable String right,
                                @Valid @RequestBody ReportRequest body) {
        comparisons.report(user, left, right, body.reason());
        return ResponseEntity.accepted().build();
    }

    /** The visitor's address, as the gateway saw it (the first X-Forwarded-For entry). */
    static String visitor(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].strip();
        }
        return request.getRemoteAddr();
    }
}
