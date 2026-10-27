package com.marketwave.station.api;

import com.marketwave.station.application.ReviewService;
import com.marketwave.station.application.StationService;
import com.marketwave.station.application.StationViews.OwnedStation;
import com.marketwave.station.application.StationViews.PendingStation;
import com.marketwave.station.application.StationViews.ReportView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Admins and moderators: new stations to approve, and reported reviews. */
@RestController
@RequestMapping("/api/v1/stations/admin")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
@Tag(name = "Stations (staff)")
public class AdminStationController {

    public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {
    }

    private final StationService stations;
    private final ReviewService reviews;

    public AdminStationController(StationService stations, ReviewService reviews) {
        this.stations = stations;
        this.reviews = reviews;
    }

    @GetMapping("/pending")
    @Operation(summary = "New stations waiting for approval, oldest first")
    List<PendingStation> pending() {
        return stations.pending();
    }

    @PostMapping("/{id}/approve")
    OwnedStation approve(@PathVariable UUID id) {
        return stations.approve(id);
    }

    @PostMapping("/{id}/reject")
    OwnedStation reject(@PathVariable UUID id, @Valid @RequestBody ReasonRequest body) {
        return stations.reject(id, body.reason());
    }

    @PostMapping("/{id}/suspend")
    OwnedStation suspend(@PathVariable UUID id, @Valid @RequestBody ReasonRequest body) {
        return stations.suspend(id, body.reason());
    }

    @PostMapping("/{id}/reinstate")
    OwnedStation reinstate(@PathVariable UUID id) {
        return stations.reinstate(id);
    }

    @GetMapping("/reports")
    @Operation(summary = "Reported reviews waiting for a moderator")
    List<ReportView> reports() {
        return reviews.openReports();
    }

    @PostMapping("/reviews/{reviewId}/hide")
    ResponseEntity<Void> hide(@PathVariable UUID reviewId) {
        reviews.hide(reviewId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reports/{reportId}/dismiss")
    ResponseEntity<Void> dismiss(@PathVariable UUID reportId) {
        reviews.dismiss(reportId);
        return ResponseEntity.noContent().build();
    }
}
