package com.marketwave.commerce.domain;

import com.marketwave.commons.core.id.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

/**
 * One line of a registration's history: registered, moved to a stage (with the stage's name
 * at the time, in case the dealer renames it later), a deposit recorded, cancelled or removed.
 */
@Entity
@Table(name = "preorder_updates")
public class PreorderUpdate implements Persistable<UUID> {

    public enum Kind { REGISTERED, STAGE, DEPOSIT, CANCELLED, REMOVED }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "preorder_id", nullable = false, updatable = false)
    private UUID preorderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, updatable = false)
    private Kind kind;

    @Column(name = "stage_key", updatable = false)
    private String stageKey;

    @Column(name = "stage_label", updatable = false)
    private String stageLabel;

    @Column(name = "note", updatable = false)
    private String note;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private UUID actorId;

    @Column(name = "at", nullable = false, updatable = false)
    private Instant at;

    @Transient
    private boolean stored;

    protected PreorderUpdate() {
    }

    public PreorderUpdate(UUID preorderId, Kind kind, PreorderStage stage, String note, UUID actorId, Instant at) {
        this.id = UuidV7.generate();
        this.preorderId = preorderId;
        this.kind = kind;
        this.stageKey = stage == null ? null : stage.key();
        this.stageLabel = stage == null ? null : stage.label();
        this.note = note == null || note.isBlank() ? null : note.strip();
        this.actorId = actorId;
        this.at = at;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        stored = true;
    }

    @Override
    public boolean isNew() {
        return !stored;
    }

    @Override
    public UUID getId() { return id; }
    public UUID getPreorderId() { return preorderId; }
    public Kind getKind() { return kind; }
    public String getStageKey() { return stageKey; }
    public String getStageLabel() { return stageLabel; }
    public String getNote() { return note; }
    public UUID getActorId() { return actorId; }
    public Instant getAt() { return at; }
}
