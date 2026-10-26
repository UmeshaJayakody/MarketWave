package com.marketwave.rental.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A traveller asks a bus for their trip. The operator answers with a price (or declines); the
 * traveller confirms one quote, which books the bus for those days. The traveller can withdraw
 * until the trip starts, and the operator marks it done afterwards.
 */
@Entity
@Table(name = "trip_requests")
public class TripRequest extends BaseEntity {

    public enum Status { REQUESTED, QUOTED, CONFIRMED, DECLINED, WITHDRAWN, COMPLETED }

    private static final BigDecimal MAX_PRICE = new BigDecimal("100000000");

    @Column(name = "trip_id", nullable = false, updatable = false)
    private UUID tripId;

    @Column(name = "bus_id", nullable = false, updatable = false)
    private UUID busId;

    @Column(name = "host_id", nullable = false, updatable = false)
    private UUID hostId;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(name = "traveller_id", nullable = false, updatable = false)
    private UUID travellerId;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Column(name = "group_size", nullable = false)
    private int groupSize;

    @Column(name = "distance_km", nullable = false)
    private int distanceKm;

    @Column(name = "message")
    private String message;

    @Column(name = "phone", nullable = false)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "quote_amount")
    private BigDecimal quoteAmount;

    @Column(name = "quote_note")
    private String quoteNote;

    @Column(name = "owner_message")
    private String ownerMessage;

    @Column(name = "quoted_at")
    private Instant quotedAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    protected TripRequest() {
    }

    public TripRequest(Trip trip, TripBus bus, String phone, String message, String idempotencyKey) {
        super(UuidV7.generate());
        this.tripId = trip.getId();
        this.busId = bus.getId();
        this.hostId = bus.getHostId();
        this.ownerId = bus.getOwnerId();
        this.travellerId = trip.getTravellerId();
        this.startsOn = trip.getStartsOn();
        this.endsOn = trip.getEndsOn();
        this.groupSize = trip.getGroupSize();
        this.distanceKm = trip.getDistanceKm();
        this.phone = phone.strip();
        this.message = cut(message, 1000);
        this.idempotencyKey = idempotencyKey;
        this.status = Status.REQUESTED;
    }

    /** The operator's price, and what it includes; they can change it until it's confirmed. */
    public void quote(BigDecimal amount, String note, String reply, Instant now) {
        require(status == Status.REQUESTED || status == Status.QUOTED, "Only an open request can be quoted");
        if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX_PRICE) > 0) {
            throw new BusinessRuleException("INVALID_QUOTE", "Enter the price for the whole trip");
        }
        quoteAmount = amount;
        quoteNote = cut(note, 1000);
        ownerMessage = cut(reply, 500);
        quotedAt = now;
        status = Status.QUOTED;
    }

    public void decline(String reply) {
        require(status == Status.REQUESTED || status == Status.QUOTED, "Only an open request can be declined");
        ownerMessage = cut(reply, 500);
        status = Status.DECLINED;
    }

    /** The traveller takes the quote: the bus is theirs for the trip's days. */
    public void confirm(Instant now) {
        require(status == Status.QUOTED, "Only a quoted request can be confirmed");
        status = Status.CONFIRMED;
        confirmedAt = now;
    }

    /** The traveller calls it off, before the trip starts (or another bus was confirmed). */
    public void withdraw(LocalDate today) {
        require(status == Status.REQUESTED || status == Status.QUOTED || status == Status.CONFIRMED, "This request is already closed");
        require(status != Status.CONFIRMED || today.isBefore(startsOn), "The trip has started: talk to the operator");
        status = Status.WITHDRAWN;
    }

    public void complete(LocalDate today) {
        require(status == Status.CONFIRMED, "Only a confirmed trip can be completed");
        require(!today.isBefore(startsOn), "The trip hasn't started yet");
        status = Status.COMPLETED;
    }

    public boolean isOpen() {
        return status == Status.REQUESTED || status == Status.QUOTED;
    }

    public boolean overlaps(LocalDate from, LocalDate to) {
        return !startsOn.isAfter(to) && !from.isAfter(endsOn);
    }

    public boolean isReviewableOn(LocalDate today) {
        return status == Status.COMPLETED || (status == Status.CONFIRMED && today.isAfter(endsOn));
    }

    public boolean involves(UUID userId) {
        return travellerId.equals(userId) || ownerId.equals(userId);
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new BusinessRuleException("REQUEST_CLOSED", message);
        }
    }

    private static String cut(String text, int max) {
        String value = Checks.blankToNull(text);
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    public UUID getTripId() { return tripId; }
    public UUID getBusId() { return busId; }
    public UUID getHostId() { return hostId; }
    public UUID getOwnerId() { return ownerId; }
    public UUID getTravellerId() { return travellerId; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public int getGroupSize() { return groupSize; }
    public int getDistanceKm() { return distanceKm; }
    public String getMessage() { return message; }
    public String getPhone() { return phone; }
    public Status getStatus() { return status; }
    public BigDecimal getQuoteAmount() { return quoteAmount; }
    public String getQuoteNote() { return quoteNote; }
    public String getOwnerMessage() { return ownerMessage; }
    public Instant getQuotedAt() { return quotedAt; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public String getIdempotencyKey() { return idempotencyKey; }
}
