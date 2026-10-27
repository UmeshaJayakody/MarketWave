package com.marketwave.station.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A customer asks for a time at a station; the owner accepts or declines it. Until then (and
 * after accepting, before the time) the customer can cancel.
 */
@Entity
@Table(name = "bookings")
public class Booking extends BaseEntity {

    public enum Status { REQUESTED, ACCEPTED, DECLINED, CANCELLED }

    /** @param service the station's service, or null to agree it on the phone */
    public record Request(UUID stationId, UUID customerId, String customerName, String customerEmail,
                          String customerPhone, ServiceItem service, Instant startsAt, String note, String idempotencyKey) {
    }

    @Column(name = "station_id", nullable = false, updatable = false)
    private UUID stationId;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(name = "customer_name", nullable = false)
    private String customerName;

    @Column(name = "customer_email")
    private String customerEmail;

    @Column(name = "customer_phone", nullable = false)
    private String customerPhone;

    @Column(name = "service_key")
    private String serviceKey;

    @Column(name = "service_name")
    private String serviceName;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "note")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "owner_message")
    private String ownerMessage;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    protected Booking() {
    }

    public Booking(Request request) {
        super(UuidV7.generate());
        this.stationId = request.stationId();
        this.customerId = request.customerId();
        this.customerName = request.customerName() == null || request.customerName().isBlank() ? "Customer" : request.customerName().strip();
        this.customerEmail = request.customerEmail();
        this.customerPhone = request.customerPhone().strip();
        this.serviceKey = request.service() == null ? null : request.service().getKey();
        this.serviceName = request.service() == null ? null : request.service().getName();
        this.startsAt = request.startsAt();
        this.note = request.note() == null || request.note().isBlank() ? null : request.note().strip();
        this.idempotencyKey = request.idempotencyKey();
        this.status = Status.REQUESTED;
    }

    public void accept(String message) {
        require(status == Status.REQUESTED, "Only a request waiting for an answer can be accepted");
        status = Status.ACCEPTED;
        ownerMessage = trim(message);
    }

    public void decline(String message) {
        require(status == Status.REQUESTED, "Only a request waiting for an answer can be declined");
        status = Status.DECLINED;
        ownerMessage = trim(message);
    }

    /** The customer calls it off, any time before it starts. */
    public void cancel(Instant now) {
        require(status == Status.REQUESTED || status == Status.ACCEPTED, "This booking is already closed");
        require(now.isBefore(startsAt), "This booking has already started");
        status = Status.CANCELLED;
    }

    public boolean isOpen() {
        return status == Status.REQUESTED || status == Status.ACCEPTED;
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new BusinessRuleException("BOOKING_CLOSED", message);
        }
    }

    private static String trim(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        String text = message.strip();
        return text.length() > 500 ? text.substring(0, 500) : text;
    }

    public UUID getStationId() { return stationId; }
    public UUID getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public String getCustomerPhone() { return customerPhone; }
    public String getServiceKey() { return serviceKey; }
    public String getServiceName() { return serviceName; }
    public Instant getStartsAt() { return startsAt; }
    public String getNote() { return note; }
    public Status getStatus() { return status; }
    public String getOwnerMessage() { return ownerMessage; }
    public String getIdempotencyKey() { return idempotencyKey; }
}
