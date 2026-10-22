package com.marketwave.rental.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/** Days the owner keeps the vehicle back (servicing, their own use); both days included. */
@Entity
@Table(name = "rental_blocks")
public class Block extends BaseEntity {

    @Column(name = "vehicle_id", nullable = false, updatable = false)
    private UUID vehicleId;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Column(name = "note")
    private String note;

    protected Block() {
    }

    public Block(UUID vehicleId, LocalDate startsOn, LocalDate endsOn, String note, LocalDate today) {
        super(UuidV7.generate());
        if (startsOn == null || endsOn == null || endsOn.isBefore(startsOn)) {
            throw new BusinessRuleException("INVALID_DATES", "The last day must be on or after the first");
        }
        if (endsOn.isBefore(today)) {
            throw new BusinessRuleException("INVALID_DATES", "These days have passed");
        }
        if (startsOn.plusDays(366).isBefore(endsOn)) {
            throw new BusinessRuleException("INVALID_DATES", "Block at most a year at a time");
        }
        this.vehicleId = vehicleId;
        this.startsOn = startsOn;
        this.endsOn = endsOn;
        this.note = Checks.blankToNull(note) == null ? null : note.strip().substring(0, Math.min(200, note.strip().length()));
    }

    public boolean overlaps(LocalDate from, LocalDate to) {
        return !startsOn.isAfter(to) && !from.isAfter(endsOn);
    }

    public UUID getVehicleId() { return vehicleId; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public String getNote() { return note; }
}
