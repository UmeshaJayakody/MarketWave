package com.marketwave.rental.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Someone thinks a review shouldn't be there; a moderator hides the review or dismisses the report.
 * The review is of a rental vehicle or of a trip bus.
 */
@Entity
@Table(name = "rental_review_reports")
public class ReviewReport extends BaseEntity {

    public enum Reason { SPAM, OFFENSIVE, FALSE, OTHER }

    public enum Status { OPEN, HIDDEN, DISMISSED }

    public enum Subject { VEHICLE, BUS }

    @Enumerated(EnumType.STRING)
    @Column(name = "subject", nullable = false, updatable = false)
    private Subject subject;

    @Column(name = "review_id", nullable = false, updatable = false)
    private UUID reviewId;

    @Column(name = "reporter_id", nullable = false, updatable = false)
    private UUID reporterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false)
    private Reason reason;

    @Column(name = "note")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    protected ReviewReport() {
    }

    public ReviewReport(Subject subject, UUID reviewId, UUID reporterId, Reason reason, String note) {
        super(UuidV7.generate());
        this.subject = subject;
        this.reviewId = reviewId;
        this.reporterId = reporterId;
        this.reason = reason;
        this.note = note == null || note.isBlank() ? null : note.strip().substring(0, Math.min(500, note.strip().length()));
        this.status = Status.OPEN;
    }

    public void resolve(Status outcome) {
        if (status != Status.OPEN) {
            throw new BusinessRuleException("REPORT_CLOSED", "This report was already dealt with");
        }
        if (outcome == Status.OPEN) {
            throw new IllegalArgumentException("A report is resolved as hidden or dismissed");
        }
        this.status = outcome;
    }

    public Subject getSubject() { return subject; }
    public UUID getReviewId() { return reviewId; }
    public UUID getReporterId() { return reporterId; }
    public Reason getReason() { return reason; }
    public String getNote() { return note; }
    public Status getStatus() { return status; }
}
