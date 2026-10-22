package com.marketwave.rental.api;

import com.marketwave.rental.application.ReviewService;
import com.marketwave.rental.application.VehicleService;
import com.marketwave.rental.application.RentalViews.OwnedVehicle;
import com.marketwave.rental.application.RentalViews.PendingVehicle;
import com.marketwave.rental.application.RentalViews.ReportView;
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

/** Admins and moderators: new vehicles to approve, and reported reviews. */
@RestController
@RequestMapping("/api/v1/rentals/admin")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
@Tag(name = "Rentals (staff)")
public class AdminRentalController {

    public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {
    }

    private final VehicleService vehicles;
    private final ReviewService reviews;

    public AdminRentalController(VehicleService vehicles, ReviewService reviews) {
        this.vehicles = vehicles;
        this.reviews = reviews;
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
