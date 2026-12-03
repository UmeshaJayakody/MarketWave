package com.marketwave.rental.api;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.RentalViews.ReviewView;
import com.marketwave.rental.application.TripReviewService;
import com.marketwave.rental.application.TripService;
import com.marketwave.rental.application.TripViews.RequestDetail;
import com.marketwave.rental.application.TripViews.RequestView;
import com.marketwave.rental.application.TripViews.TripDetail;
import com.marketwave.rental.application.TripViews.TripSummary;
import com.marketwave.rental.application.TripViews.TripView;
import com.marketwave.rental.domain.ReviewReport;
import com.marketwave.rental.domain.Trip;
import com.marketwave.rental.domain.TripPurpose;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Trips (each private to its traveller), the buses asked for them, and the operator's answers.
 * Everything here needs a signed-in user: a trip is only ever seen by its traveller and the
 * operators they asked.
 */
@RestController
@RequestMapping("/api/v1/rentals")
@Tag(name = "Trips")
public class TripController {

    /** @param minute minutes after midnight, Sri Lanka time; null for "some time that day" */
    public record StopRequest(LocalDate day, Integer minute, String place, Double latitude, Double longitude, String note,
                              boolean overnight) {
    }

    /** @param version on an edit, the version the traveller started from */
    public record TripRequest(String title, TripPurpose purpose, int groupSize, LocalDate startsOn, LocalDate endsOn,
                              String pickupPlace, double pickupLatitude, double pickupLongitude, String notes,
                              List<StopRequest> stops, Long version) {

        Trip.Plan toPlan() {
            return new Trip.Plan(title, purpose, groupSize, startsOn, endsOn, pickupPlace, pickupLatitude, pickupLongitude, notes,
                    stops == null ? List.of() : stops.stream().map(stop -> new Trip.Stop(stop.day(), stop.minute(), stop.place(),
                            stop.latitude(), stop.longitude(), stop.note(), stop.overnight())).toList());
        }
    }

    public record AskRequest(String phone, @Size(max = 1000) String message) {
    }

    public record QuoteRequest(@NotNull BigDecimal amount, @Size(max = 1000) String note, @Size(max = 500) String message) {
    }

    public record AnswerRequest(@Size(max = 500) String message) {
    }

    public record ReviewRequest(@Min(1) @Max(5) int rating, @Size(max = 1000) String comment) {
    }

    public record ReplyRequest(@Size(max = 1000) String text) {
    }

    public record ReportRequest(ReviewReport.Reason reason, @Size(max = 500) String note) {
    }

    private final TripService trips;
    private final TripReviewService reviews;

    public TripController(TripService trips, TripReviewService reviews) {
        this.trips = trips;
        this.reviews = reviews;
    }

    // ── Travellers: trips ──

    @PostMapping("/trips")
    @Operation(summary = "Plan a trip: who's going, when, where the bus picks you up, and the schedule day by day")
    ResponseEntity<TripView> create(AuthenticatedUser traveller, @Valid @RequestBody TripRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(trips.create(traveller, body.toPlan()));
    }

    @GetMapping("/trips")
    @Operation(summary = "Your trips, the latest first, with where each one's bus stands")
    List<TripSummary> mine(AuthenticatedUser traveller) {
        return trips.mine(traveller);
    }

    @GetMapping("/trips/{id}")
    @Operation(summary = "One of your trips with every bus you asked")
    TripDetail get(AuthenticatedUser traveller, @PathVariable UUID id) {
        return trips.get(traveller, id);
    }

    @PutMapping("/trips/{id}")
    @Operation(summary = "Change a trip", description = "New days or a bigger group withdraw the requests still waiting; "
            + "once a bus is confirmed, only the schedule within its days can change.")
    TripView update(AuthenticatedUser traveller, @PathVariable UUID id, @Valid @RequestBody TripRequest body) {
        if (body.version() == null) {
            throw new BadRequestException("VERSION_REQUIRED", "Send the trip's version with the edit");
        }
        return trips.update(traveller, id, body.version(), body.toPlan());
    }

    @PostMapping("/trips/{id}/cancel")
    @Operation(summary = "Call the trip off; every bus asked or confirmed hears about it")
    TripView cancel(AuthenticatedUser traveller, @PathVariable UUID id) {
        return trips.cancel(traveller, id);
    }

    @PostMapping("/trips/{id}/requests")
    @Operation(summary = "Ask a bus for the trip; repeat with the same Idempotency-Key to get the same request back")
    ResponseEntity<RequestView> ask(AuthenticatedUser traveller, @PathVariable UUID id, @RequestParam UUID busId,
                                    @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
                                    @Valid @RequestBody AskRequest body) {
        TripService.Asked asked = trips.ask(traveller, id, busId, new TripService.NewRequest(body.phone(), body.message()),
                idempotencyKey);
        return ResponseEntity.status(asked.created() ? HttpStatus.CREATED : HttpStatus.OK).body(asked.request());
    }

    // ── Requests: both sides ──

    @GetMapping("/trip-requests")
    @Operation(summary = "The operator's trip requests that haven't ended (all of them with all=true), soonest first")
    List<RequestView> inbox(AuthenticatedUser owner, @RequestParam(defaultValue = "false") boolean all) {
        return trips.inbox(owner, all);
    }

    @GetMapping("/trip-requests/{id}")
    @Operation(summary = "A request with its trip's whole schedule, for the traveller or the bus's operator")
    RequestDetail detail(AuthenticatedUser user, @PathVariable UUID id) {
        return trips.detail(user, id);
    }

    @PostMapping("/trip-requests/{id}/quote")
    @Operation(summary = "The operator's price for the whole trip; it can change until the traveller confirms")
    RequestView quote(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody QuoteRequest body) {
        return trips.quote(owner, id, body.amount(), body.note(), body.message());
    }

    @PostMapping("/trip-requests/{id}/decline")
    RequestView decline(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody AnswerRequest body) {
        return trips.decline(owner, id, body.message());
    }

    @PostMapping("/trip-requests/{id}/complete")
    @Operation(summary = "The trip is done: the traveller can now review the bus and its crew")
    RequestView complete(AuthenticatedUser owner, @PathVariable UUID id) {
        return trips.complete(owner, id);
    }

    @PostMapping("/trip-requests/{id}/confirm")
    @Operation(summary = "Take the operator's quote: the bus is booked for the trip, and the trip's other requests are withdrawn")
    RequestView confirm(AuthenticatedUser traveller, @PathVariable UUID id) {
        return trips.confirm(traveller, id);
    }

    @PostMapping("/trip-requests/{id}/withdraw")
    @Operation(summary = "No longer want this bus (a confirmed one, before the trip starts)")
    RequestView withdraw(AuthenticatedUser traveller, @PathVariable UUID id) {
        return trips.withdraw(traveller, id);
    }

    // ── Reviews ──

    @PutMapping("/trip-requests/{id}/review")
    @Operation(summary = "Review the bus and its crew once the trip is over, or change your review")
    ReviewView review(AuthenticatedUser traveller, @PathVariable UUID id, @Valid @RequestBody ReviewRequest body) {
        return reviews.write(traveller, id, body.rating(), body.comment());
    }

    @PutMapping("/trip-reviews/{reviewId}/reply")
    @Operation(summary = "The operator's reply under a review; empty removes it")
    ReviewView reply(AuthenticatedUser owner, @PathVariable UUID reviewId, @Valid @RequestBody ReplyRequest body) {
        return reviews.reply(owner, reviewId, body.text());
    }

    @PostMapping("/trip-reviews/{reviewId}/report")
    @Operation(summary = "Report a bus review to the moderators")
    ResponseEntity<Void> report(AuthenticatedUser reporter, @PathVariable UUID reviewId, @Valid @RequestBody ReportRequest body) {
        reviews.report(reporter, reviewId, body.reason(), body.note());
        return ResponseEntity.accepted().build();
    }
}
