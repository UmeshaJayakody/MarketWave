package com.marketwave.site.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.core.text.Slugs;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** A post on a store's blog. Body text uses a small Markdown subset and is never rendered as HTML. */
@Entity
@Table(name = "blog_posts")
public class BlogPost extends BaseEntity {

    public enum Status { DRAFT, PUBLISHED }

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(name = "slug", nullable = false)
    private String slug;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "excerpt")
    private String excerpt;

    @Column(name = "body", nullable = false)
    private String body;

    @Column(name = "cover_url")
    private String coverUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "author_id", nullable = false, updatable = false)
    private UUID authorId;

    protected BlogPost() {
    }

    public BlogPost(UUID storeId, UUID authorId, String title, String excerpt, String body, String coverUrl) {
        super(UuidV7.generate());
        this.storeId = storeId;
        this.authorId = authorId;
        this.status = Status.DRAFT;
        edit(title, excerpt, body, coverUrl);
        this.slug = Slugs.slugifyUnique(this.title, getId());
    }

    public void edit(String newTitle, String newExcerpt, String newBody, String newCoverUrl) {
        String trimmedTitle = newTitle == null ? "" : newTitle.strip();
        if (trimmedTitle.length() < 4 || trimmedTitle.length() > 160) {
            throw new BadRequestException("INVALID_TITLE", "A post title needs 4-160 characters");
        }
        if (newBody == null || newBody.isBlank() || newBody.length() > 20_000) {
            throw new BadRequestException("INVALID_BODY", "Write 1-20,000 characters");
        }
        this.title = trimmedTitle;
        this.excerpt = newExcerpt == null || newExcerpt.isBlank() ? null : newExcerpt.strip();
        this.body = newBody.strip();
        this.coverUrl = newCoverUrl == null || newCoverUrl.isBlank() ? null : newCoverUrl.strip();
    }

    public void publish(Instant now) {
        if (status == Status.DRAFT) {
            status = Status.PUBLISHED;
            publishedAt = publishedAt == null ? now : publishedAt;
        }
    }

    public void unpublish() {
        status = Status.DRAFT;
    }

    public UUID getStoreId() { return storeId; }
    public String getSlug() { return slug; }
    public String getTitle() { return title; }
    public String getExcerpt() { return excerpt; }
    public String getBody() { return body; }
    public String getCoverUrl() { return coverUrl; }
    public Status getStatus() { return status; }
    public Instant getPublishedAt() { return publishedAt; }
    public UUID getAuthorId() { return authorId; }
}
