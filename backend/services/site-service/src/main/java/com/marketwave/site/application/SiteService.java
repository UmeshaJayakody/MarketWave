package com.marketwave.site.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.site.application.StoreViews.DraftView;
import com.marketwave.site.application.StoreViews.PublishedSite;
import com.marketwave.site.application.StoreViews.SiteAccounts;
import com.marketwave.site.application.StoreViews.VersionView;
import com.marketwave.site.application.port.ResultCache;
import com.marketwave.site.domain.Site;
import com.marketwave.site.domain.SiteRepository;
import com.marketwave.site.domain.SiteVersion;
import com.marketwave.site.domain.SiteVersionRepository;
import com.marketwave.site.domain.Store;
import com.marketwave.site.domain.StoreRepository;
import com.marketwave.site.domain.StoreRole.Permission;
import com.marketwave.site.domain.document.SiteDocumentValidator;
import com.marketwave.site.domain.event.SitePublished;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * The website lifecycle: autosaved draft, publish to an immutable version, restore any old
 * version. Visitors read the published version through a shared cache that is evicted
 * after every change (see {@link SiteChanged}).
 */
@Service
public class SiteService {

    static final Duration PUBLISHED_TTL = Duration.ofMinutes(10);
    static final int MAX_DOCUMENT_CHARS = SiteDocumentValidator.MAX_DOCUMENT_CHARS;

    private final SiteRepository sites;
    private final SiteVersionRepository versions;
    private final StoreRepository stores;
    private final StoreAccess access;
    private final StoreService storeService;
    private final TemplateCatalog templates;
    private final ResultCache cache;
    private final DomainEventPublisher events;
    private final ApplicationEventPublisher localEvents;
    private final JsonMapper json;
    private final Clock clock;

    public SiteService(SiteRepository sites, SiteVersionRepository versions, StoreRepository stores, StoreAccess access,
                       StoreService storeService, TemplateCatalog templates, ResultCache cache,
                       DomainEventPublisher events, ApplicationEventPublisher localEvents, JsonMapper json, Clock clock) {
        this.sites = sites;
        this.versions = versions;
        this.stores = stores;
        this.access = access;
        this.storeService = storeService;
        this.templates = templates;
        this.cache = cache;
        this.events = events;
        this.localEvents = localEvents;
        this.json = json;
        this.clock = clock;
    }

    public static String cacheKey(String handle) {
        return "site:" + handle.toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public DraftView draft(AuthenticatedUser user, UUID storeId) {
        StoreAccess.Granted granted = access.require(storeId, user.id(), Permission.EDIT_SITE);
        return view(granted.store(), site(storeId));
    }

    /**
     * Autosave. {@code expectedVersion} is the version the editor last loaded (If-Match): if
     * someone saved since, this fails with 409 instead of silently overwriting their work.
     */
    @Transactional
    public DraftView saveDraft(AuthenticatedUser user, UUID storeId, JsonNode document, long expectedVersion) {
        StoreAccess.Granted granted = access.require(storeId, user.id(), Permission.EDIT_SITE);
        Site site = site(storeId);
        requireVersion(site, expectedVersion);
        ObjectNode normalized = SiteDocumentValidator.validate(document);
        site.saveDraft(serialize(normalized), user.id());
        return view(granted.store(), sites.saveAndFlush(site));
    }

    /** Publishes the current draft as the next version and makes it live. */
    @Transactional
    public DraftView publish(AuthenticatedUser user, UUID storeId, String note) {
        StoreAccess.Granted granted = access.require(storeId, user.id(), Permission.PUBLISH_SITE);
        Site site = site(storeId);
        publishDraft(granted.store(), site, note, user.id());
        return view(granted.store(), sites.saveAndFlush(site));
    }

    @Transactional(readOnly = true)
    public List<VersionView> versions(AuthenticatedUser user, UUID storeId) {
        access.require(storeId, user.id(), Permission.EDIT_SITE);
        Site site = site(storeId);
        return versions.findBySiteIdOrderByNumberDesc(site.getId(), Limit.of(50)).stream()
                .map(version -> new VersionView(version.getId(), version.getNumber(), version.getNote(),
                        version.getPublishedAt(), version.getPublishedBy(), version.getId().equals(site.getPublishedVersionId())))
                .toList();
    }

    /**
     * Rollback: the old version becomes the draft and is published again as a new version,
     * so history only ever grows and the rollback itself can be undone.
     */
    @Transactional
    public DraftView restore(AuthenticatedUser user, UUID storeId, UUID versionId) {
        StoreAccess.Granted granted = access.require(storeId, user.id(), Permission.PUBLISH_SITE);
        Site site = site(storeId);
        SiteVersion old = versions.findByIdAndSiteId(versionId, site.getId())
                .orElseThrow(() -> new NotFoundException("Site version", versionId));
        site.saveDraft(old.getDocument(), user.id());
        publishDraft(granted.store(), site, "Restored version " + old.getNumber(), user.id());
        return view(granted.store(), sites.saveAndFlush(site));
    }

    /** Replaces the draft with a starter template (the live site is untouched until published). */
    @Transactional
    public DraftView applyTemplate(AuthenticatedUser user, UUID storeId, String templateId, long expectedVersion) {
        StoreAccess.Granted granted = access.require(storeId, user.id(), Permission.EDIT_SITE);
        Store store = granted.store();
        Site site = site(storeId);
        requireVersion(site, expectedVersion);
        ObjectNode document = templates.instantiate(templateId, Map.of("storeName", store.getName(),
                "city", store.getCity() == null ? "" : store.getCity(), "phone", store.getPhone() == null ? "" : store.getPhone()));
        site.saveDraft(serialize(SiteDocumentValidator.validate(document)), user.id());
        return view(store, sites.saveAndFlush(site));
    }

    /** The live site for visitors; {@code document} is null while the store has not published yet. */
    @Transactional(readOnly = true)
    public PublishedSite published(String handle) {
        return cache.get(cacheKey(handle), PublishedSite.class, PUBLISHED_TTL, () -> {
            Store store = stores.findByHandleIgnoringCase(handle).filter(Store::isActive)
                    .orElseThrow(() -> new NotFoundException("Site", handle));
            Site site = site(store.getId());
            if (!site.isPublished()) {
                return new PublishedSite(storeService.publicView(store), null, null, null);
            }
            SiteVersion live = versions.findById(site.getPublishedVersionId()).orElseThrow();
            return new PublishedSite(storeService.publicView(store), json.readTree(live.getDocument()),
                    live.getNumber(), live.getPublishedAt());
        });
    }

    /** The site's customer accounts: open only once it is published with accounts switched on. */
    public SiteAccounts accounts(String handle) {
        PublishedSite site = published(handle);
        JsonNode document = site.document();
        return new SiteAccounts(site.store().id(), site.store().handle(), site.store().name(), site.store().logoUrl(),
                site.store().email(), document == null ? null : textOrNull(document.at("/theme/primary")),
                SiteDocumentValidator.featureOn(document, "accounts"),
                document == null ? null : textOrNull(document.at("/emails/signOff")));
    }

    private static String textOrNull(JsonNode node) {
        return node.isString() ? node.stringValue() : null;
    }

    private void publishDraft(Store store, Site site, String note, UUID by) {
        int number = versions.findFirstBySiteIdOrderByNumberDesc(site.getId()).map(SiteVersion::getNumber).orElse(0) + 1;
        SiteVersion version = versions.save(new SiteVersion(site.getId(), number, site.getDraft(), note, clock.instant(), by));
        site.published(version);
        events.publish(Topics.SITE_EVENTS, new SitePublished(store.getId(), store.getHandle(), number, by));
        localEvents.publishEvent(new SiteChanged(store.getHandle()));
    }

    private Site site(UUID storeId) {
        return sites.findByStoreId(storeId).orElseThrow(() -> new NotFoundException("Site", storeId));
    }

    private static void requireVersion(Site site, long expectedVersion) {
        if (site.getVersion() != expectedVersion) {
            throw new ConflictException("STALE_VERSION",
                    "This site was changed somewhere else (another tab or teammate). Reload to get the latest draft.");
        }
    }

    private String serialize(JsonNode document) {
        String text = json.writeValueAsString(document);
        if (text.length() > MAX_DOCUMENT_CHARS) {
            throw new BadRequestException("SITE_TOO_LARGE",
                    "The site is too large. Remove some blocks or shorten long texts.");
        }
        return text;
    }

    private DraftView view(Store store, Site site) {
        Integer publishedNumber = site.isPublished()
                ? versions.findById(site.getPublishedVersionId()).map(SiteVersion::getNumber).orElse(null) : null;
        return new DraftView(store.getId(), store.getHandle(), json.readTree(site.getDraft()), site.getVersion(),
                publishedNumber, site.getPublishedAt());
    }
}
