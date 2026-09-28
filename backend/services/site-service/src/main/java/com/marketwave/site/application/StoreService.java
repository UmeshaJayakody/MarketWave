package com.marketwave.site.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.text.Slugs;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.commons.security.Roles;
import com.marketwave.site.application.StoreViews.HandleCheck;
import com.marketwave.site.application.StoreViews.MyStore;
import com.marketwave.site.application.StoreViews.OpeningHours;
import com.marketwave.site.application.StoreViews.PublicStore;
import com.marketwave.site.application.StoreViews.Social;
import com.marketwave.site.application.StoreViews.StoreCard;
import com.marketwave.site.application.StoreViews.StoreDetails;
import com.marketwave.site.domain.Site;
import com.marketwave.site.domain.SiteRepository;
import com.marketwave.site.domain.Store;
import com.marketwave.site.domain.StoreMember;
import com.marketwave.site.domain.StoreMemberRepository;
import com.marketwave.site.domain.StoreRepository;
import com.marketwave.site.domain.StoreRole;
import com.marketwave.site.domain.StoreRole.Permission;
import com.marketwave.site.domain.StoreStatus;
import com.marketwave.site.domain.event.StoreCreated;
import com.marketwave.site.domain.event.StoreUpdated;
import com.marketwave.site.domain.document.SiteDocumentValidator;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.time.Clock;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class StoreService {

    /** One store per owner for now; staff can still work on several. */
    public static final int MAX_OWNED_STORES = 1;
    private static final List<String> DAYS = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private final StoreRepository stores;
    private final StoreMemberRepository members;
    private final SiteRepository sites;
    private final StoreAccess access;
    private final TemplateCatalog templates;
    private final DomainEventPublisher events;
    private final ApplicationEventPublisher localEvents;
    private final JsonMapper json;
    private final Clock clock;

    public StoreService(StoreRepository stores, StoreMemberRepository members, SiteRepository sites, StoreAccess access,
                        TemplateCatalog templates, DomainEventPublisher events, ApplicationEventPublisher localEvents,
                        JsonMapper json, Clock clock) {
        this.stores = stores;
        this.members = members;
        this.sites = sites;
        this.access = access;
        this.templates = templates;
        this.events = events;
        this.localEvents = localEvents;
        this.json = json;
        this.clock = clock;
    }

    public record CreateStore(String name, String handle, String country, String city, String phone, String templateId) {
    }

    public record ProfileInput(String name, String tagline, String description, String logoUrl, String coverUrl,
                               String phone, String whatsapp, String email, String address, String city, String country,
                               Double latitude, Double longitude, List<OpeningHours> openingHours, Social social) {
    }

    @Transactional(readOnly = true)
    public HandleCheck checkHandle(String handle) {
        String normalized = handle == null ? "" : handle.strip().toLowerCase(Locale.ROOT);
        if (!Slugs.isValidHandle(normalized)) {
            return new HandleCheck(normalized, false, Slugs.RESERVED_HANDLES.contains(normalized)
                    ? "That address is reserved" : "Use 3-40 lower-case letters, digits or dashes, starting with a letter");
        }
        return stores.existsByHandle(normalized)
                ? new HandleCheck(normalized, false, "That address is taken")
                : new HandleCheck(normalized, true, null);
    }

    /** Opens a store with its website drafted from a template; the owner publishes when ready. */
    @Transactional
    public StoreDetails create(AuthenticatedUser user, CreateStore request) {
        if (!user.hasRole(Roles.SELLER)) {
            throw new ForbiddenException("SELLER_ROLE_REQUIRED", "Switch on selling in your account to open a store");
        }
        if (!user.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address before opening a store");
        }
        if (members.countByIdUserIdAndRole(user.id(), StoreRole.OWNER) >= MAX_OWNED_STORES) {
            throw new BusinessRuleException("STORE_LIMIT", "You already have a store");
        }
        if (request.phone() == null || request.phone().isBlank()) {
            throw new BadRequestException("PHONE_REQUIRED", "Add a phone number buyers can call", Map.of("field", "phone"));
        }
        HandleCheck check = checkHandle(request.handle());
        if (!check.available()) {
            throw new ConflictException("HANDLE_UNAVAILABLE", check.reason(), Map.of("field", "handle"));
        }

        Store store = new Store(check.handle(), request.name(), country(request.country()), clean(request.city()),
                request.phone().strip(), user.id());
        try {
            stores.saveAndFlush(store);
        } catch (DataIntegrityViolationException e) {
            // Someone took the handle between the check and the insert.
            throw new ConflictException("HANDLE_UNAVAILABLE", "That address is taken", Map.of("field", "handle"));
        }
        members.save(new StoreMember(store.getId(), user.id(), StoreRole.OWNER, clock.instant()));
        var document = templates.instantiate(request.templateId(),
                Map.of("storeName", store.getName(), "city", store.getCity() == null ? "" : store.getCity(),
                        "phone", store.getPhone()));
        sites.save(new Site(store.getId(), json.writeValueAsString(SiteDocumentValidator.validate(document)), user.id()));
        events.publish(Topics.SITE_EVENTS, new StoreCreated(store.getId(), store.getHandle(), store.getName(), user.id(),
                store.getCountry(), store.getCity()));
        return new StoreDetails(publicView(store), StoreRole.OWNER, store.getStatus().name(), false, null);
    }

    @Transactional(readOnly = true)
    public List<MyStore> mine(UUID userId) {
        List<StoreMember> memberships = members.findByIdUserId(userId);
        Map<UUID, Store> byId = stores.findAllById(memberships.stream().map(StoreMember::storeId).toList()).stream()
                .collect(Collectors.toMap(Store::getId, Function.identity()));
        return memberships.stream().filter(member -> byId.containsKey(member.storeId())).map(member -> {
            Store store = byId.get(member.storeId());
            Site site = sites.findByStoreId(store.getId()).orElse(null);
            return new MyStore(store.getId(), store.getHandle(), store.getName(), store.getLogoUrl(), member.role(),
                    site != null && site.isPublished(), site == null ? null : site.getPublishedAt());
        }).toList();
    }

    @Transactional(readOnly = true)
    public StoreDetails details(AuthenticatedUser user, UUID storeId) {
        StoreMember member = members.find(storeId, user.id()).orElseThrow(() -> new NotFoundException("Store", storeId));
        Store store = stores.findById(storeId).orElseThrow(() -> new NotFoundException("Store", storeId));
        Site site = sites.findByStoreId(storeId).orElse(null);
        return new StoreDetails(publicView(store), member.role(), store.getStatus().name(),
                site != null && site.isPublished(), site == null ? null : site.getPublishedAt());
    }

    @Transactional
    public StoreDetails updateProfile(AuthenticatedUser user, UUID storeId, ProfileInput input) {
        StoreAccess.Granted granted = access.require(storeId, user.id(), Permission.MANAGE_PROFILE);
        Store store = granted.store();
        store.updateProfile(new Store.Profile(input.name(), clean(input.tagline()), clean(input.description()),
                url("logoUrl", input.logoUrl()), url("coverUrl", input.coverUrl()), clean(input.phone()),
                clean(input.whatsapp()), clean(input.email()), clean(input.address()), clean(input.city()),
                country(input.country()), input.latitude(), input.longitude(), hours(input.openingHours()),
                url("facebook", social(input, Social::facebook)), url("instagram", social(input, Social::instagram)),
                url("youtube", social(input, Social::youtube)), url("tiktok", social(input, Social::tiktok))));
        events.publish(Topics.SITE_EVENTS, new StoreUpdated(store.getId(), store.getHandle(), store.getName(),
                store.getLogoUrl(), store.getCity()));
        localEvents.publishEvent(new SiteChanged(store.getHandle()));
        Site site = sites.findByStoreId(storeId).orElse(null);
        return new StoreDetails(publicView(store), granted.member().role(), store.getStatus().name(),
                site != null && site.isPublished(), site == null ? null : site.getPublishedAt());
    }

    /** Active stores with a published website, for the dealer directory. */
    @Transactional(readOnly = true)
    public List<StoreCard> directory(String query, String city, int limit) {
        Specification<Store> spec = (root, criteria, builder) -> {
            var subquery = criteria.subquery(UUID.class);
            var site = subquery.from(Site.class);
            subquery.select(site.get("storeId")).where(builder.isNotNull(site.get("publishedVersionId")));
            return builder.and(builder.equal(root.get("status"), StoreStatus.ACTIVE), root.get("id").in(subquery));
        };
        if (query != null && !query.isBlank()) {
            String like = "%" + query.strip().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "") + "%";
            spec = spec.and((root, criteria, builder) -> builder.like(builder.lower(root.get("name")), like));
        }
        if (city != null && !city.isBlank()) {
            spec = spec.and((root, criteria, builder) ->
                    builder.equal(builder.lower(root.get("city")), city.strip().toLowerCase(Locale.ROOT)));
        }
        return stores.findAll(spec, PageRequest.of(0, Math.clamp(limit, 1, 100), Sort.by("name"))).stream()
                .map(store -> new StoreCard(store.getId(), store.getHandle(), store.getName(), store.getTagline(),
                        store.getLogoUrl(), store.getCoverUrl(), store.getCity(), store.getCountry()))
                .toList();
    }

    PublicStore publicView(Store store) {
        return new PublicStore(store.getId(), store.getHandle(), store.getName(), store.getTagline(),
                store.getDescription(), store.getLogoUrl(), store.getCoverUrl(), store.getPhone(), store.getWhatsapp(),
                store.getEmail(), store.getAddress(), store.getCity(), store.getCountry(), store.getLatitude(),
                store.getLongitude(), json.readValue(store.getOpeningHours(), new TypeReference<List<OpeningHours>>() {
                }), new Social(store.getFacebookUrl(), store.getInstagramUrl(), store.getYoutubeUrl(),
                store.getTiktokUrl()));
    }

    // ── Input checks ────────────────────────────────────────────────────────────────────

    private String hours(List<OpeningHours> hours) {
        if (hours == null) {
            return "[]";
        }
        Set<String> seen = new HashSet<>();
        for (OpeningHours entry : hours) {
            if (entry.day() == null || !DAYS.contains(entry.day()) || !seen.add(entry.day())) {
                throw new BadRequestException("INVALID_HOURS", "Each day (MON-SUN) can appear once", Map.of("field", "openingHours"));
            }
            try {
                if (!LocalTime.parse(entry.open()).isBefore(LocalTime.parse(entry.close()))) {
                    throw new BadRequestException("INVALID_HOURS", entry.day() + ": opening must be before closing",
                            Map.of("field", "openingHours"));
                }
            } catch (DateTimeParseException | NullPointerException e) {
                throw new BadRequestException("INVALID_HOURS", entry.day() + ": use times like 08:30",
                        Map.of("field", "openingHours"));
            }
        }
        List<OpeningHours> ordered = hours.stream().sorted((a, b) -> DAYS.indexOf(a.day()) - DAYS.indexOf(b.day())).toList();
        return json.writeValueAsString(ordered);
    }

    private static String social(ProfileInput input, Function<Social, String> link) {
        return input.social() == null ? null : link.apply(input.social());
    }

    private static String url(String field, String value) {
        String text = clean(value);
        if (text == null) {
            return null;
        }
        try {
            URI uri = URI.create(text);
            if (uri.getHost() != null && ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))) {
                return text;
            }
        } catch (IllegalArgumentException e) {
            // fall through
        }
        throw new BadRequestException("INVALID_URL", "Use a full web address starting with https://", Map.of("field", field));
    }

    private static String country(String value) {
        String code = value == null || value.isBlank() ? "LK" : value.strip().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z]{2}")) {
            throw new BadRequestException("INVALID_COUNTRY", "Use a two-letter country code", Map.of("field", "country"));
        }
        return code;
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
