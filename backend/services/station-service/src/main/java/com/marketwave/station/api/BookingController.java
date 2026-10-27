package com.marketwave.station.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.station.application.BookingService;
import com.marketwave.station.application.BookingService.NewBooking;
import com.marketwave.station.application.BookingService.Requested;
import com.marketwave.station.application.StationViews.BookingView;
import com.marketwave.station.application.StationViews.SlotView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/stations")
@Tag(name = "Station bookings")
public class BookingController {

    public record BookingRequest(String serviceKey, @NotNull Instant startsAt, String phone, @Size(max = 500) String note) {
    }

    public record AnswerRequest(@Size(max = 500) String message) {
    }

    private final BookingService bookings;

    public BookingController(BookingService bookings) {
        this.bookings = bookings;
    }

    @GetMapping("/{id}/slots")
    @Operation(summary = "A day's booking times, and which still have a free bay")
    List<SlotView> slots(@PathVariable UUID id, @RequestParam LocalDate date) {
        return bookings.slots(id, date);
    }

    @PostMapping("/{id}/bookings")
    @Operation(summary = "Ask for a time; repeat with the same Idempotency-Key to get the same request back")
    ResponseEntity<BookingView> request(AuthenticatedUser customer, @PathVariable UUID id,
                                        @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
                                        @Valid @RequestBody BookingRequest body) {
        Requested requested = bookings.request(customer, id,
                new NewBooking(body.serviceKey(), body.startsAt(), body.phone(), body.note()), idempotencyKey);
        return ResponseEntity.status(requested.created() ? HttpStatus.CREATED : HttpStatus.OK).body(requested.booking());
    }

    @GetMapping("/bookings/mine")
    List<BookingView> mine(AuthenticatedUser customer) {
        return bookings.mine(customer);
    }

    @PostMapping("/bookings/{bookingId}/cancel")
    BookingView cancel(AuthenticatedUser customer, @PathVariable UUID bookingId) {
        return bookings.cancel(customer, bookingId);
    }

    // ── Owners ──

    @GetMapping("/{id}/bookings")
    @Operation(summary = "The station's bookings from today on", description = "all=true includes declined and cancelled ones.")
    List<BookingView> forStation(AuthenticatedUser owner, @PathVariable UUID id,
                                 @RequestParam(defaultValue = "false") boolean all) {
        return bookings.forStation(owner, id, all);
    }

    @PostMapping("/{id}/bookings/{bookingId}/accept")
    BookingView accept(AuthenticatedUser owner, @PathVariable UUID id, @PathVariable UUID bookingId,
                       @Valid @RequestBody(required = false) AnswerRequest body) {
        return bookings.accept(owner, id, bookingId, body == null ? null : body.message());
    }

    @PostMapping("/{id}/bookings/{bookingId}/decline")
    BookingView decline(AuthenticatedUser owner, @PathVariable UUID id, @PathVariable UUID bookingId,
                        @Valid @RequestBody(required = false) AnswerRequest body) {
        return bookings.decline(owner, id, bookingId, body == null ? null : body.message());
    }
}
