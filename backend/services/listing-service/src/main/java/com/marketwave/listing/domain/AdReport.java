package com.marketwave.listing.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.util.UUID;

/** A buyer flagged an ad (scam, wrong details...). Moderators resolve or dismiss it. */
@Entity
@Table(name = "ad_reports")
public class AdReport extends BaseEntity {

    public enum Reason {
        SCAM, WRONG_DETAILS, ALREADY_SOLD, DUPLICATE, OFFENSIVE, OTHER
    }

    public enum Status {
        OPEN, RESOLVED, DISMISSED
    }

    @Column(name = "ad_id", nullable = false, updatable = false)
    private UUID adId;

    @Column(name = "reporter_id", nullable = false, updatable = false)
    private UUID reporterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, updatable = false)
    private Reason reason;

    @Column(name = "details", updatable = false)
    private String details;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "resolved_by")
    private UUID resolvedBy;

    @Column(name = "resolution")
    private String resolution;

    protected AdReport() {
    }

    public AdReport(UUID adId, UUID reporterId, Reason reason, String details) {
        super(UuidV7.generate());
        this.adId = adId;
        this.reporterId = reporterId;
        this.reason = reason;
        this.details = details;
        this.status = Status.OPEN;
    }

    public void close(UUID moderatorId, boolean actionTaken, String resolution) {
        if (status != Status.OPEN) {
            throw new BusinessRuleException("REPORT_ALREADY_CLOSED", "This report was already handled");
        }
        this.status = actionTaken ? Status.RESOLVED : Status.DISMISSED;
        this.resolvedBy = moderatorId;
        this.resolution = resolution;
    }

    public UUID getAdId() { return adId; }
    public UUID getReporterId() { return reporterId; }
    public Reason getReason() { return reason; }
    public String getDetails() { return details; }
    public Status getStatus() { return status; }
    public UUID getResolvedBy() { return resolvedBy; }
    public String getResolution() { return resolution; }
}
