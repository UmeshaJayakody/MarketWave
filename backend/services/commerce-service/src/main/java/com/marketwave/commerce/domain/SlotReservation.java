package com.marketwave.commerce.domain;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The slot behind one submission of an ad (State pattern on {@link Status}):
 * <pre>
 *   REJECTED (waiting for payment) ─slot found─▶ RESERVED ─ad went live─▶ CONSUMED
 *        └──────────── ad withdrawn, rejected or deleted ───────────▶ RELEASED ◀─┘ (from RESERVED)
 * </pre>
 * A released credit goes back to the wallet; a released free slot simply stops counting.
 */
@Entity
@Table(name = "slot_reservations")
public class SlotReservation extends BaseEntity {

    public enum Status { RESERVED, CONSUMED, RELEASED, REJECTED }

    public enum Source { FREE, CREDIT }

    @Column(name = "ad_id", nullable = false, updatable = false)
    private UUID adId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "category_id", nullable = false, updatable = false)
    private int categoryId;

    @Column(name = "country", nullable = false, updatable = false)
    private String country;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Enumerated(EnumType.STRING)
    @Column(name = "source")
    private Source source;

    @Column(name = "period")
    private LocalDate period;

    protected SlotReservation() {
    }

    /** A new submission, waiting for a decision (REJECTED until a slot is found). */
    public SlotReservation(UUID adId, UUID userId, int categoryId, String country) {
        super(UuidV7.generate());
        this.adId = adId;
        this.userId = userId;
        this.categoryId = categoryId;
        this.country = country;
        this.status = Status.REJECTED;
    }

    public void reserveFree(LocalDate month) {
        requireWaiting();
        status = Status.RESERVED;
        source = Source.FREE;
        period = month;
    }

    public void reserveWithCredit() {
        requireWaiting();
        status = Status.RESERVED;
        source = Source.CREDIT;
        period = null;
    }

    /** The ad went live: the slot is used up and is no longer given back. */
    public boolean consume() {
        if (status != Status.RESERVED) {
            return false;
        }
        status = Status.CONSUMED;
        return true;
    }

    /** The ad will not be published: free the slot. Returns true if a paid credit should go back. */
    public boolean release() {
        boolean refundCredit = status == Status.RESERVED && source == Source.CREDIT;
        if (status == Status.RESERVED || status == Status.REJECTED) {
            status = Status.RELEASED;
        }
        return refundCredit;
    }

    public boolean isHeld() {
        return status == Status.RESERVED;
    }

    public boolean isWaiting() {
        return status == Status.REJECTED;
    }

    private void requireWaiting() {
        if (status != Status.REJECTED) {
            throw new IllegalStateException("Reservation for ad " + adId + " is already " + status);
        }
    }

    public UUID getAdId() { return adId; }
    public UUID getUserId() { return userId; }
    public int getCategoryId() { return categoryId; }
    public String getCountry() { return country; }
    public Status getStatus() { return status; }
    public Source getSource() { return source; }
    public LocalDate getPeriod() { return period; }
}
