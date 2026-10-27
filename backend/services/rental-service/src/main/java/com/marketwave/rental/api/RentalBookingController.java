package com.marketwave.rental.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.BookingService;
import com.marketwave.rental.application.BookingService.NewBooking;
import com.marketwave.rental.application.BookingService.Requested;
import com.marketwave.rental.application.RentalViews.BookingView;
import com.marketwave.rental.application.RentalViews.ReviewView;
import com.marketwave.rental.application.ReviewService;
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

@RestController
@RequestMapping("/api/v1/rentals")
@Tag(name = "Rental bookings")
public class RentalBookingController {

    /** @param pickupMinute and {@code returnMinute}: minutes after midnight, Sri Lanka time */
    public record BookingRequest(@NotNull LocalDate startsOn, @NotNull LocalDate endsOn,
                                 @Min(0) @Max(1439) int pickupMinute, @Min(0) @Max(1439) int returnMinute,
                                 boolean withDriver, String phone, @Size(max = 200) String pickupPlace,
                                 @Size(max = 1000) String message) {
    }

    public record AnswerRequest(@Size(max = 500) String message) {
    }

    public record DepositRequest(@NotNull BigDecimal amount, @Size(max = 60) String reference, @NotNull LocalDate paidOn) {
    }

    public record ReviewRequest(@Min(1) @Max(5) int rating, @Size(max = 1000) String comment) {
    }

    private final BookingService bookings;
    private final ReviewService reviews;

    public RentalBookingController(BookingService bookings, ReviewService reviews) {
        this.bookings = bookings;
        this.reviews = reviews;
    }

    @PostMapping("/vehicles/{id}/bookings")
    @Operation(summary = "Ask for days; repeat with the same Idempotency-Key to get the same request back")
    ResponseEntity<BookingView> request(AuthenticatedUser renter, @PathVariable UUID id,
                                        @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
                                        @Valid @RequestBody BookingRequest body) {
        Requested requested = bookings.request(renter, id, new NewBooking(body.startsOn(), body.endsOn(), body.pickupMinute(),
                body.returnMinute(), body.withDriver(), body.phone(), body.pickupPlace(), body.message()), idempotencyKey);
        return ResponseEntity.status(requested.created() ? HttpStatus.CREATED : HttpStatus.OK).body(requested.booking());
    }

    @GetMapping("/bookings/mine")
    @Operation(summary = "The vehicles you've asked to rent, newest first")
    List<BookingView> mine(AuthenticatedUser renter) {
        return bookings.mine(renter);
    }

    @GetMapping("/bookings/hosting")
    @Operation(summary = "Requests and bookings for your vehicles", description = "all=true includes past and closed ones.")
    List<BookingView> hosting(AuthenticatedUser owner, @RequestParam(required = false) UUID vehicleId,
                              @RequestParam(defaultValue = "false") boolean all) {
        return bookings.forOwner(owner, vehicleId, all);
    }

    @GetMapping("/bookings/{id}")
    BookingView get(AuthenticatedUser user, @PathVariable UUID id) {
        return bookings.get(user, id);
    }

    @PostMapping("/bookings/{id}/cancel")
    BookingView cancel(AuthenticatedUser renter, @PathVariable UUID id) {
        return bookings.cancel(renter, id);
    }

    @PostMapping("/bookings/{id}/accept")
    BookingView accept(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody(required = false) AnswerRequest body) {
        return bookings.accept(owner, id, body == null ? null : body.message());
    }

    @PostMapping("/bookings/{id}/decline")
    BookingView decline(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody(required = false) AnswerRequest body) {
        return bookings.decline(owner, id, body == null ? null : body.message());
    }

    @PostMapping("/bookings/{id}/deposit")
    @Operation(summary = "Note the deposit the renter paid you")
    BookingView deposit(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody DepositRequest body) {
        return bookings.recordDeposit(owner, id, body.amount(), body.reference(), body.paidOn());
    }

    @PostMapping("/bookings/{id}/complete")
    @Operation(summary = "The vehicle is back: the renter can now review it")
    BookingView complete(AuthenticatedUser owner, @PathVariable UUID id) {
        return bookings.complete(owner, id);
    }

    @PutMapping("/bookings/{id}/review")
    @Operation(summary = "Review a rental once it's over, or change your review")
    ReviewView review(AuthenticatedUser renter, @PathVariable UUID id, @Valid @RequestBody ReviewRequest body) {
        return reviews.write(renter, id, body.rating(), body.comment());
    }
}
