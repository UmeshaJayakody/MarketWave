package com.marketwave.site.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.net.URI;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * An article in Reviews & guides, written by MarketWave staff. The slug is fixed when the
 * guide is created, so a published address keeps working when the title is edited.
 */
@Entity
@Table(name = "guides")
public class Guide extends BaseEntity {

    public enum Status { DRAFT, PUBLISHED }

    public enum Category { REVIEW, BUYING_GUIDE, MAINTENANCE, SAFETY, NEWS }

    public static final String DEFAULT_BYLINE = "MarketWave editors";
    private static final int WORDS_PER_MINUTE = 200;
    private static final Pattern WORDS = Pattern.compile("\\S+");
    private static final Pattern SLUG = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    @Column(name = "slug", nullable = false, updatable = false)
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
    @Column(name = "category", nullable = false)
    private Category category;

    @Column(name = "brand_slug")
    private String brandSlug;

    @Column(name = "model_slug")
    private String modelSlug;

    @Column(name = "byline", nullable = false)
    private String byline;

    @Column(name = "reading_minutes", nullable = false)
    private int readingMinutes;

    @Column(name = "featured", nullable = false)
    private boolean featured;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "author_id", nullable = false, updatable = false)
    private UUID authorId;

    protected Guide() {
    }

    public Guide(String slug, UUID authorId, Content content) {
        super(UuidV7.generate());
        if (slug == null || !SLUG.matcher(slug).matches() || slug.length() > 160) {
            throw new BadRequestException("INVALID_SLUG", "A guide address needs letters, digits and single dashes");
        }
        this.slug = slug;
        this.authorId = authorId;
        this.status = Status.DRAFT;
        edit(content);
    }

    /** What an editor can change. */
    public record Content(String title, String excerpt, String body, String coverUrl, Category category,
                          String brandSlug, String modelSlug, String byline, boolean featured) {
    }

    public void edit(Content content) {
        String trimmedTitle = content.title() == null ? "" : content.title().strip();
        if (trimmedTitle.length() < 4 || trimmedTitle.length() > 160) {
            throw new BadRequestException("INVALID_TITLE", "A guide title needs 4-160 characters");
        }
        if (content.body() == null || content.body().isBlank() || content.body().length() > 40_000) {
            throw new BadRequestException("INVALID_BODY", "Write 1-40,000 characters");
        }
        if (content.category() == null) {
            throw new BadRequestException("INVALID_CATEGORY", "Choose a category");
        }
        this.title = trimmedTitle;
        this.excerpt = blankToNull(content.excerpt());
        this.body = content.body().strip();
        this.coverUrl = webAddress(content.coverUrl());
        this.category = content.category();
        this.brandSlug = slugOrNull(content.brandSlug());
        this.modelSlug = this.brandSlug == null ? null : slugOrNull(content.modelSlug());
        this.byline = blankToNull(content.byline()) == null ? DEFAULT_BYLINE : content.byline().strip();
        this.featured = content.featured();
        this.readingMinutes = readingMinutes(this.body);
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

    public boolean isPublished() {
        return status == Status.PUBLISHED;
    }

    /** At 200 words a minute, rounded up; never less than a minute. */
    public static int readingMinutes(String text) {
        long words = WORDS.matcher(text == null ? "" : text).results().count();
        return (int) Math.max(1, (words + WORDS_PER_MINUTE - 1) / WORDS_PER_MINUTE);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String slugOrNull(String value) {
        String slug = blankToNull(value);
        if (slug == null) {
            return null;
        }
        slug = slug.toLowerCase(Locale.ROOT);
        if (!SLUG.matcher(slug).matches() || slug.length() > 80) {
            throw new BadRequestException("INVALID_VEHICLE", "Make and model are slugs such as toyota and aqua");
        }
        return slug;
    }

    /** Covers are shown as images: only http(s) addresses with a host. */
    private static String webAddress(String value) {
        String url = blankToNull(value);
        if (url == null) {
            return null;
        }
        try {
            URI uri = URI.create(url);
            if ((!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null
                    || url.length() > 500) {
                throw new IllegalArgumentException();
            }
            return url;
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("INVALID_COVER", "Use a full http(s) address for the cover image");
        }
    }

    public String getSlug() { return slug; }
    public String getTitle() { return title; }
    public String getExcerpt() { return excerpt; }
    public String getBody() { return body; }
    public String getCoverUrl() { return coverUrl; }
    public Category getCategory() { return category; }
    public String getBrandSlug() { return brandSlug; }
    public String getModelSlug() { return modelSlug; }
    public String getByline() { return byline; }
    public int getReadingMinutes() { return readingMinutes; }
    public boolean isFeatured() { return featured; }
    public Status getStatus() { return status; }
    public Instant getPublishedAt() { return publishedAt; }
    public UUID getAuthorId() { return authorId; }
}
