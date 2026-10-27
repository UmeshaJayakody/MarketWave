package com.marketwave.listing.domain;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Audit trail: who (or which automatic check) decided what about an ad, and why. */
@Entity
@Table(name = "moderation_decisions")
public class ModerationDecision extends BaseEntity {

    public enum Action {
        AUTO_REJECTED, AUTO_FLAGGED, AUTO_APPROVED, APPROVED, REJECTED, REMOVED
    }

    @Column(name = "ad_id", nullable = false, updatable = false)
    private UUID adId;

    /** Null for decisions made by the automatic pipeline. */
    @Column(name = "moderator_id", updatable = false)
    private UUID moderatorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, updatable = false)
    private Action action;

    @Column(name = "reason", updatable = false)
    private String reason;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "findings", nullable = false, updatable = false)
    private List<String> findings = new ArrayList<>();

    protected ModerationDecision() {
    }

    public ModerationDecision(UUID adId, UUID moderatorId, Action action, String reason, List<String> findings) {
        super(UuidV7.generate());
        this.adId = adId;
        this.moderatorId = moderatorId;
        this.action = action;
        this.reason = reason;
        this.findings = new ArrayList<>(findings);
    }

    public UUID getAdId() { return adId; }
    public UUID getModeratorId() { return moderatorId; }
    public Action getAction() { return action; }
    public String getReason() { return reason; }
    public List<String> getFindings() { return List.copyOf(findings); }
}
