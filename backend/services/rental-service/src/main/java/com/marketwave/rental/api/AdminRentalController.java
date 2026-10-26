package com.marketwave.rental.api;

import com.marketwave.rental.application.ReviewService;
import com.marketwave.rental.application.TripBusService;
import com.marketwave.rental.application.TripReviewService;
import com.marketwave.rental.application.TripViews.OwnedBus;
import com.marketwave.rental.application.TripViews.PendingBus;
import com.marketwave.rental.application.VehicleService;
import com.marketwave.rental.application.RentalViews.OwnedVehicle;
import com.marketwave.rental.application.RentalViews.PendingVehicle;
import com.marketwave.rental.application.RentalViews.ReportView;
import com.marketwave.rental.domain.ReviewReport;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** Admins and moderators: new vehicles and trip buses to approve, and reported reviews. */
@RestController
@RequestMapping("/api/v1/rentals/admin")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
@Tag(name = "Rentals (staff)")
public class AdminRentalController {

    public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {
    }

    private final VehicleService vehicles;
    private final ReviewService reviews;
    private final TripBusService buses;
    private final TripReviewService busReviews;

    public AdminRentalController(VehicleService vehicles, ReviewService reviews, TripBusService buses,
                                 TripReviewService busReviews) {
        this.vehicles = vehicles;
        this.reviews = reviews;
        this.buses = buses;
        this.busReviews = busReviews;
    }

    @GetMapping("/pending")
    @Operation(summary = "New vehicles waiting for approval, oldest first")
    List<PendingVehicle> pending() {
        return vehicles.pending();
    }

    @PostMapping("/{id}/approve")
    OwnedVehicle approve(@PathVariable UUID id) {
        return vehicles.approve(id);
    }

    @PostMapping("/{id}/reject")
    OwnedVehicle reject(@PathVariable UUID id, @Valid @RequestBody ReasonRequest body) {
        return vehicles.reject(id, body.reason());
    }

    @PostMapping("/{id}/suspend")
    OwnedVehicle suspend(@PathVariable UUID id, @Valid @RequestBody ReasonRequest body) {
        return vehicles.suspend(id, body.reason());
    }

    @PostMapping("/{id}/reinstate")
    OwnedVehicle reinstate(@PathVariable UUID id) {
        return vehicles.reinstate(id);
    }

    // ── Trip buses ──

    @GetMapping("/trip-buses/pending")
    @Operation(summary = "New trip buses waiting for approval, oldest first, with their crew")
    List<PendingBus> pendingBuses() {
        return buses.pending();
    }

    @PostMapping("/trip-buses/{id}/approve")
    OwnedBus approveBus(@PathVariable UUID id) {
        return buses.approve(id);
    }

    @PostMapping("/trip-buses/{id}/reject")
    OwnedBus rejectBus(@PathVariable UUID id, @Valid @RequestBody ReasonRequest body) {
        return buses.reject(id, body.reason());
    }

    @PostMapping("/trip-buses/{id}/suspend")
    OwnedBus suspendBus(@PathVariable UUID id, @Valid @RequestBody ReasonRequest body) {
        return buses.suspend(id, body.reason());
    }

    @PostMapping("/trip-buses/{id}/reinstate")
    OwnedBus reinstateBus(@PathVariable UUID id) {
        return buses.reinstate(id);
    }

    // ── Reviews ──

    @GetMapping("/reports")
    @Operation(summary = "Reported reviews of vehicles and trip buses waiting for a moderator, oldest first")
    List<ReportView> reports() {
        return Stream.concat(reviews.openReports().stream(), busReviews.openReports().stream())
                .sorted(Comparator.comparing(ReportView::createdAt)).toList();
    }

    @PostMapping("/reviews/{reviewId}/hide")
    @Operation(summary = "Take a review down", description = "subject=BUS for a trip bus's review.")
    ResponseEntity<Void> hide(@PathVariable UUID reviewId,
                              @RequestParam(defaultValue = "VEHICLE") ReviewReport.Subject subject) {
        if (subject == ReviewReport.Subject.BUS) {
            busReviews.hide(reviewId);
        } else {
            reviews.hide(reviewId);
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reports/{reportId}/dismiss")
    ResponseEntity<Void> dismiss(@PathVariable UUID reportId) {
        reviews.dismiss(reportId);
        return ResponseEntity.noContent().build();
    }
}
