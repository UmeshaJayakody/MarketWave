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
 * A renter asks for days; the owner accepts or declines. The price is worked out when asked and
 * kept. Renters pay the owner directly: the owner records the deposit when it is paid, and marks
 * the rental completed once the vehicle is back, which lets the renter review it.
 */
@Entity
@Table(name = "rental_bookings")
public class RentalBooking extends BaseEntity {

    public enum Status { REQUESTED, ACCEPTED, DECLINED, CANCELLED, COMPLETED }

    /** @param pickupMinute and {@code returnMinute}: minutes after midnight, Sri Lanka time */
    public record Request(RentalVehicle vehicle, UUID renterId, String renterName, String renterEmail, String renterPhone,
                          LocalDate startsOn, LocalDate endsOn, int pickupMinute, int returnMinute, boolean withDriver,
                          String pickupPlace, String message, RentalVehicle.Quote quote, String idempotencyKey) {
    }

    @Column(name = "vehicle_id", nullable = false, updatable = false)
    private UUID vehicleId;

    @Column(name = "host_id", nullable = false, updatable = false)
    private UUID hostId;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(name = "renter_id", nullable = false, updatable = false)
    private UUID renterId;

    @Column(name = "renter_name", nullable = false)
    private String renterName;

    @Column(name = "renter_email")
    private String renterEmail;

    @Column(name = "renter_phone", nullable = false)
    private String renterPhone;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Column(name = "pickup_minute", nullable = false)
    private int pickupMinute;

    @Column(name = "return_minute", nullable = false)
    private int returnMinute;

    @Column(name = "with_driver", nullable = false)
    private boolean withDriver;

    @Column(name = "pickup_place")
    private String pickupPlace;

    @Column(name = "message")
    private String message;

    @Column(name = "days", nullable = false)
    private int days;

    @Column(name = "vehicle_amount", nullable = false)
    private BigDecimal vehicleAmount;

    @Column(name = "driver_amount", nullable = false)
    private BigDecimal driverAmount;

    @Column(name = "total", nullable = false)
    private BigDecimal total;

    @Column(name = "deposit")
    private BigDecimal deposit;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "owner_message")
    private String ownerMessage;

    @Column(name = "deposit_paid")
    private BigDecimal depositPaid;

    @Column(name = "deposit_reference")
    private String depositReference;

    @Column(name = "deposit_paid_on")
    private LocalDate depositPaidOn;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    protected RentalBooking() {
    }

    public RentalBooking(Request request) {
        super(UuidV7.generate());
        RentalVehicle vehicle = request.vehicle();
        if (request.pickupMinute() < 0 || request.pickupMinute() > 1439 || request.returnMinute() < 0 || request.returnMinute() > 1439) {
            throw new BusinessRuleException("INVALID_TIME", "Pick a pickup and return time");
        }
        this.vehicleId = vehicle.getId();
        this.hostId = vehicle.getHostId();
        this.ownerId = vehicle.getOwnerId();
        this.renterId = request.renterId();
        this.renterName = Checks.blank(request.renterName()) ? "Renter" : request.renterName().strip();
        this.renterEmail = request.renterEmail();
        this.renterPhone = request.renterPhone().strip();
        this.startsOn = request.startsOn();
        this.endsOn = request.endsOn();
        this.pickupMinute = request.pickupMinute();
        this.returnMinute = request.returnMinute();
        this.withDriver = request.withDriver();
        this.pickupPlace = cut(request.pickupPlace(), 200);
        this.message = cut(request.message(), 1000);
        this.days = request.quote().days();
        this.vehicleAmount = request.quote().vehicleAmount();
        this.driverAmount = request.quote().driverAmount();
        this.total = request.quote().total();
        this.deposit = request.quote().deposit();
        this.idempotencyKey = request.idempotencyKey();
        this.status = Status.REQUESTED;
    }

    public void accept(String reply) {
        require(status == Status.REQUESTED, "Only a request waiting for an answer can be accepted");
        status = Status.ACCEPTED;
        ownerMessage = cut(reply, 500);
    }

    public void decline(String reply) {
        require(status == Status.REQUESTED, "Only a request waiting for an answer can be declined");
        status = Status.DECLINED;
        ownerMessage = cut(reply, 500);
    }

    /** The renter calls it off, any time before the pickup day. */
    public void cancel(LocalDate today) {
        require(status == Status.REQUESTED || status == Status.ACCEPTED, "This booking is already closed");
        require(today.isBefore(startsOn), "The rental has already started: talk to the owner");
        status = Status.CANCELLED;
    }

    /** The owner notes the deposit the renter paid them. */
    public void recordDeposit(BigDecimal amount, String reference, LocalDate paidOn, LocalDate today) {
        require(status == Status.ACCEPTED || status == Status.COMPLETED, "Record a deposit on an accepted booking");
        if (amount == null || amount.signum() <= 0 || amount.compareTo(new BigDecimal("10000000")) > 0) {
            throw new BusinessRuleException("INVALID_DEPOSIT", "Enter the amount paid");
        }
        if (paidOn == null || paidOn.isAfter(today)) {
            throw new BusinessRuleException("INVALID_DEPOSIT", "The day it was paid can't be in the future");
        }
        depositPaid = amount;
        depositReference = cut(reference, 60);
        depositPaidOn = paidOn;
    }

    /** The vehicle is back: the rental is done, and the renter may review it. */
    public void complete(LocalDate today, Instant now) {
        require(status == Status.ACCEPTED, "Only an accepted booking can be completed");
        require(!today.isBefore(startsOn), "The rental hasn't started yet");
        status = Status.COMPLETED;
        completedAt = now;
    }

    public boolean overlaps(LocalDate from, LocalDate to) {
        return !startsOn.isAfter(to) && !from.isAfter(endsOn);
    }

    /** The renter may review once the rental is completed, or its return day has passed. */
    public boolean isReviewableOn(LocalDate today) {
        return status == Status.COMPLETED || (status == Status.ACCEPTED && today.isAfter(endsOn));
    }

    public boolean involves(UUID userId) {
        return renterId.equals(userId) || ownerId.equals(userId);
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new BusinessRuleException("BOOKING_CLOSED", message);
        }
    }

    private static String cut(String text, int max) {
        String value = Checks.blankToNull(text);
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    public UUID getVehicleId() { return vehicleId; }
    public UUID getHostId() { return hostId; }
    public UUID getOwnerId() { return ownerId; }
    public UUID getRenterId() { return renterId; }
    public String getRenterName() { return renterName; }
    public String getRenterEmail() { return renterEmail; }
    public String getRenterPhone() { return renterPhone; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public int getPickupMinute() { return pickupMinute; }
    public int getReturnMinute() { return returnMinute; }
    public boolean isWithDriver() { return withDriver; }
    public String getPickupPlace() { return pickupPlace; }
    public String getMessage() { return message; }
    public int getDays() { return days; }
    public BigDecimal getVehicleAmount() { return vehicleAmount; }
    public BigDecimal getDriverAmount() { return driverAmount; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getDeposit() { return deposit; }
    public Status getStatus() { return status; }
    public String getOwnerMessage() { return ownerMessage; }
    public BigDecimal getDepositPaid() { return depositPaid; }
    public String getDepositReference() { return depositReference; }
    public LocalDate getDepositPaidOn() { return depositPaidOn; }
    public Instant getCompletedAt() { return completedAt; }
    public String getIdempotencyKey() { return idempotencyKey; }
}
