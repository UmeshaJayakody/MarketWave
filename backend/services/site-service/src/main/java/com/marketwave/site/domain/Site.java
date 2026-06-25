package com.marketwave.site.domain;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;
import java.util.UUID;

/**
 * A store's website. The draft is what the editor autosaves (optimistic locking on the
 * entity version, sent as If-Match); publishing freezes a copy as a {@link SiteVersion} and
 * points the live site at it. Old versions are never changed, so any of them can be restored.
 */
@Entity
@Table(name = "sites")
public class Site extends BaseEntity {

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(name = "draft", nullable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "CAST(? AS jsonb)")
    private String draft;

    @Column(name = "draft_updated_by")
    private UUID draftUpdatedBy;

    @Column(name = "published_version_id")
    private UUID publishedVersionId;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected Site() {
    }

    public Site(UUID storeId, String draft, UUID createdBy) {
        super(UuidV7.generate());
        this.storeId = storeId;
        this.draft = draft;
        this.draftUpdatedBy = createdBy;
    }

    /** The document must already be validated and normalized. */
    public void saveDraft(String document, UUID by) {
        this.draft = document;
        this.draftUpdatedBy = by;
    }

    public void published(SiteVersion version) {
        this.publishedVersionId = version.getId();
        this.publishedAt = version.getPublishedAt();
    }

    public boolean isPublished() {
        return publishedVersionId != null;
    }

    public UUID getStoreId() { return storeId; }
    public String getDraft() { return draft; }
    public UUID getDraftUpdatedBy() { return draftUpdatedBy; }
    public UUID getPublishedVersionId() { return publishedVersionId; }
    public Instant getPublishedAt() { return publishedAt; }
}
