package com.marketwave.site.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.text.Slugs;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.site.domain.Guide;
import com.marketwave.site.domain.GuideRepository;
import com.marketwave.site.domain.event.GuidePublished;
import com.marketwave.site.domain.event.GuideWithdrawn;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Reviews & guides: staff write and publish articles; everyone reads the published ones.
 * Who may write is checked at the controller (staff roles), not per article. What readers can
 * see goes out as events too (GuidePublished, GuideWithdrawn), for the assistant's copy.
 */
@Service
public class GuideService {

    static final int MAX_PAGE_SIZE = 24;

    private final GuideRepository guides;
    private final ApplicationEventPublisher localEvents;
    private final DomainEventPublisher events;
    private final Clock clock;

    public GuideService(GuideRepository guides, ApplicationEventPublisher localEvents, DomainEventPublisher events, Clock clock) {
        this.guides = guides;
        this.localEvents = localEvents;
        this.events = events;
        this.clock = clock;
    }

    public record GuideInput(String title, String excerpt, String body, String coverUrl, String category,
                             String brandSlug, String modelSlug, String byline, boolean featured) {
    }

    /** A guide in a list: everything but the body. */
    public record GuideSummary(String slug, String title, String excerpt, String coverUrl, String category, String brandSlug,
                               String modelSlug, String byline, int readingMinutes, boolean featured, Instant publishedAt) {
    }

    public record GuideView(UUID id, String slug, String title, String excerpt, String body, String coverUrl, String category,
                            String brandSlug, String modelSlug, String byline, int readingMinutes, boolean featured,
                            String status, Instant publishedAt, Instant updatedAt, long version) {
    }

    public record GuidePage(List<GuideSummary> items, int page, int size, long totalItems, int totalPages) {
    }

    // ── Readers ─────────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public GuidePage published(String category, int page, int size) {
        PageRequest request = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE));
        Page<Guide> found = category == null || category.isBlank()
                ? guides.findByStatusOrderByPublishedAtDesc(Guide.Status.PUBLISHED, request)
                : guides.findByStatusAndCategoryOrderByPublishedAtDesc(Guide.Status.PUBLISHED, category(category), request);
        return new GuidePage(found.getContent().stream().map(GuideService::summary).toList(), found.getNumber(),
                found.getSize(), found.getTotalElements(), found.getTotalPages());
    }

    @Transactional(readOnly = true)
    public GuideView publishedGuide(String slug) {
        return guides.findBySlugAndStatus(slug, Guide.Status.PUBLISHED).map(GuideService::view)
                .orElseThrow(() -> new NotFoundException("Guide", slug));
    }

    // ── Staff ───────────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<GuideView> all() {
        return guides.findAllByOrderByUpdatedAtDesc().stream().map(GuideService::view).toList();
    }

    @Transactional(readOnly = true)
    public GuideView get(UUID id) {
        return view(guide(id));
    }

    @Transactional
    public GuideView create(AuthenticatedUser user, GuideInput input) {
        Guide.Content content = content(input);
        return view(guides.saveAndFlush(new Guide(uniqueSlug(content.title()), user.id(), content)));
    }

    @Transactional
    public GuideView update(UUID id, GuideInput input, long expectedVersion) {
        Guide guide = guide(id);
        if (!Objects.equals(guide.getVersion(), expectedVersion)) {
            throw new ConflictException("STALE_VERSION", "This guide was changed since you opened it. Reload to get the latest.");
        }
        guide.edit(content(input));
        changed(guide);
        if (guide.isPublished()) {
            events.publish(Topics.SITE_EVENTS, published(guide));
        }
        return view(guides.saveAndFlush(guide));
    }

    @Transactional
    public GuideView publish(UUID id, boolean published) {
        Guide guide = guide(id);
        if (published) {
            guide.publish(clock.instant());
        } else {
            guide.unpublish();
        }
        localEvents.publishEvent(new GuideChanged(guide.getSlug()));
        events.publish(Topics.SITE_EVENTS, published ? published(guide) : new GuideWithdrawn(guide.getId(), guide.getSlug()));
        return view(guides.saveAndFlush(guide));
    }

    @Transactional
    public void delete(UUID id) {
        Guide guide = guide(id);
        changed(guide);
        if (guide.isPublished()) {
            events.publish(Topics.SITE_EVENTS, new GuideWithdrawn(guide.getId(), guide.getSlug()));
        }
        guides.delete(guide);
    }

    private GuidePublished published(Guide guide) {
        return new GuidePublished(guide.getId(), guide.getSlug(), guide.getTitle(), guide.getExcerpt(), guide.getBody(),
                guide.getCategory() == null ? null : guide.getCategory().name(), guide.getBrandSlug(), guide.getModelSlug(),
                clock.instant());
    }

    /** "Five things to check" becomes five-things-to-check, then -2, -3... if taken. */
    String uniqueSlug(String title) {
        String base = Slugs.slugify(title);
        if (base.isEmpty()) {
            base = "guide";
        }
        String slug = base;
        for (int n = 2; guides.existsBySlug(slug); n++) {
            slug = base + "-" + n;
        }
        return slug;
    }

    private Guide guide(UUID id) {
        return guides.findById(id).orElseThrow(() -> new NotFoundException("Guide", id));
    }

    /** Drafts are not shown anywhere, so only changes to a published guide need a refresh. */
    private void changed(Guide guide) {
        if (guide.isPublished()) {
            localEvents.publishEvent(new GuideChanged(guide.getSlug()));
        }
    }

    /** Accepts BUYING_GUIDE as well as the URL form buying-guide. */
    static Guide.Category category(String value) {
        try {
            return Guide.Category.valueOf(value.strip().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("INVALID_CATEGORY", "Unknown category: " + value);
        }
    }

    private static Guide.Content content(GuideInput input) {
        return new Guide.Content(input.title(), input.excerpt(), input.body(), input.coverUrl(),
                input.category() == null ? null : category(input.category()), input.brandSlug(), input.modelSlug(),
                input.byline(), input.featured());
    }

    private static GuideSummary summary(Guide guide) {
        return new GuideSummary(guide.getSlug(), guide.getTitle(), guide.getExcerpt(), guide.getCoverUrl(),
                guide.getCategory().name(), guide.getBrandSlug(), guide.getModelSlug(), guide.getByline(),
                guide.getReadingMinutes(), guide.isFeatured(), guide.getPublishedAt());
    }

    private static GuideView view(Guide guide) {
        return new GuideView(guide.getId(), guide.getSlug(), guide.getTitle(), guide.getExcerpt(), guide.getBody(),
                guide.getCoverUrl(), guide.getCategory().name(), guide.getBrandSlug(), guide.getModelSlug(), guide.getByline(),
                guide.getReadingMinutes(), guide.isFeatured(), guide.getStatus().name(), guide.getPublishedAt(),
                guide.getUpdatedAt(), guide.getVersion());
    }
}
