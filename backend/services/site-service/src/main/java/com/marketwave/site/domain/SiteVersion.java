package com.marketwave.site.domain;

import com.marketwave.commons.core.id.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;
import java.util.UUID;

/** An immutable, published snapshot of a site (a memento): the live site is always one of these. */
@Entity
@Table(name = "site_versions")
public class SiteVersion {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "site_id", nullable = false, updatable = false)
    private UUID siteId;

    @Column(name = "number", nullable = false, updatable = false)
    private int number;

    @Column(name = "document", nullable = false, updatable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "CAST(? AS jsonb)")
    private String document;

    @Column(name = "note", updatable = false)
    private String note;

    @Column(name = "published_at", nullable = false, updatable = false)
    private Instant publishedAt;

    @Column(name = "published_by", nullable = false, updatable = false)
    private UUID publishedBy;

    protected SiteVersion() {
    }

    public SiteVersion(UUID siteId, int number, String document, String note, Instant publishedAt, UUID publishedBy) {
        this.id = UuidV7.generate();
        this.siteId = siteId;
        this.number = number;
        this.document = document;
        this.note = note == null || note.isBlank() ? null : note.strip();
        this.publishedAt = publishedAt;
        this.publishedBy = publishedBy;
    }

    public UUID getId() { return id; }
    public UUID getSiteId() { return siteId; }
    public int getNumber() { return number; }
    public String getDocument() { return document; }
    public String getNote() { return note; }
    public Instant getPublishedAt() { return publishedAt; }
    public UUID getPublishedBy() { return publishedBy; }
}
