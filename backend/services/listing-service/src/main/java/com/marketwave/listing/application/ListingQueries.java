package com.marketwave.listing.application;

import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.paging.Cursor;
import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.listing.application.AdViews.AdCard;
import com.marketwave.listing.application.AdViews.AdDetail;
import com.marketwave.listing.application.AdViews.OwnerAd;
import com.marketwave.listing.application.port.SellerDirectory;
import com.marketwave.listing.application.port.StoreDirectory;
import com.marketwave.listing.domain.AdLike;
import com.marketwave.listing.domain.AdLikeRepository;
import com.marketwave.listing.domain.AdStatus;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleAdRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Read side of listing-service. */
@Service
@Transactional(readOnly = true)
public class ListingQueries {

    private final VehicleAdRepository ads;
    private final AdLikeRepository likes;
    private final TaxonomyService taxonomy;
    private final SellerDirectory sellers;
    private final MediaProperties media;
    private final StoreDirectory stores;

    public ListingQueries(VehicleAdRepository ads, AdLikeRepository likes, TaxonomyService taxonomy,
                          SellerDirectory sellers, MediaProperties media, StoreDirectory stores) {
        this.ads = ads;
        this.likes = likes;
        this.taxonomy = taxonomy;
        this.sellers = sellers;
        this.media = media;
        this.stores = stores;
    }

    /**
     * The public ad page, by ID or slug. Ads that are not public (drafts, rejected...) look
     * like they do not exist, except to their owner and to moderators.
     */
    public AdDetail detail(String idOrSlug, Optional<AuthenticatedUser> viewer) {
        VehicleAd ad = parseUuid(idOrSlug).flatMap(ads::findWithMediaById)
                .or(() -> ads.findWithMediaBySlug(idOrSlug))
                .orElseThrow(() -> new NotFoundException("Ad", idOrSlug));
        boolean privileged = viewer.map(user -> ad.isOwnedBy(user.id()) || user.isStaff()).orElse(false);
        if (!ad.getStatus().isPubliclyVisible() && !privileged) {
            throw new NotFoundException("Ad", idOrSlug);
        }
        Boolean liked = viewer.map(user -> likes.existsById(new AdLike.Key(user.id(), ad.getId()))).orElse(null);
        StoreDirectory.StoreRef store = ad.getStoreId() == null ? null : stores.find(ad.getStoreId()).orElse(null);
        return AdViews.detail(ad, taxonomy.names(), media, sellers.find(ad.getOwnerId()).orElse(null), store, liked);
    }

    public OwnerAd owned(AuthenticatedUser user, UUID adId) {
        VehicleAd ad = ads.findWithMediaById(adId)
                .filter(found -> found.isOwnedBy(user.id()) || user.isStaff())
                .filter(found -> found.getStatus() != AdStatus.REMOVED)
                .orElseThrow(() -> new NotFoundException("Ad", adId));
        return AdViews.owner(ad, taxonomy.names(), media);
    }

    /** "My ads", newest first; UUIDv7 IDs sort by creation time, so the ID alone is the cursor. */
    public CursorPage<OwnerAd> mine(AuthenticatedUser user, AdStatus status, String cursor, int limit) {
        Specification<VehicleAd> spec = (root, query, cb) -> cb.equal(root.get("ownerId"), user.id());
        spec = spec.and(status == null
                ? (root, query, cb) -> cb.notEqual(root.get("status"), AdStatus.REMOVED)
                : (root, query, cb) -> cb.equal(root.get("status"), status));
        if (cursor != null && !cursor.isBlank()) {
            UUID after = Cursor.decode(cursor).id();
            spec = spec.and((root, query, cb) -> cb.lessThan(root.<UUID>get("id"), after));
        }
        List<VehicleAd> rows = ads.findAll(spec, PageRequest.of(0, limit + 1, Sort.by(Sort.Direction.DESC, "id"))).getContent();
        var names = taxonomy.names();
        return CursorPage.of(rows, limit, ad -> new Cursor("", ad.getId())).map(ad -> AdViews.owner(ad, names, media));
    }

    /** The public feed with filters and keyset pagination in the chosen order. */
    public CursorPage<AdCard> search(AdSearch search, String cursor, int limit, Optional<AuthenticatedUser> viewer) {
        Specification<VehicleAd> spec = search.toSpecification();
        if (cursor != null && !cursor.isBlank()) {
            spec = spec.and(search.sort().after(Cursor.decode(cursor)));
        }
        List<VehicleAd> rows = ads.findAll(spec, PageRequest.of(0, limit + 1, search.sort().sort())).getContent();
        CursorPage<VehicleAd> page = CursorPage.of(rows, limit, search.sort()::cursorOf);
        return cards(page.items(), viewer).map(page);
    }

    public List<AdCard> latest(String country, int limit, Optional<AuthenticatedUser> viewer) {
        AdSearch search = new AdSearch(null, null, null, null, null, null, null, null, null, null, null, null, null,
                country, null, null, null, AdSearch.SortOrder.NEWEST);
        List<VehicleAd> rows = ads.findAll(search.toSpecification(), PageRequest.of(0, limit, search.sort().sort())).getContent();
        return cards(rows, viewer).cards();
    }

    /** Ads the user saved, most recently saved first. */
    public List<AdCard> liked(AuthenticatedUser user, int limit) {
        List<UUID> ids = likes.findByUser(user.id(), PageRequest.of(0, limit)).stream().map(like -> like.getId().adId()).toList();
        Map<UUID, VehicleAd> byId = ads.findAllById(ids).stream().collect(Collectors.toMap(VehicleAd::getId, Function.identity()));
        var names = taxonomy.names();
        return ids.stream().map(byId::get)
                .filter(ad -> ad != null && ad.getStatus().isPubliclyVisible())
                .map(ad -> AdViews.card(ad, names, media, true))
                .toList();
    }

    private record Cards(List<AdCard> cards) {

        CursorPage<AdCard> map(CursorPage<VehicleAd> page) {
            return new CursorPage<>(cards, page.nextCursor());
        }
    }

    private Cards cards(List<VehicleAd> rows, Optional<AuthenticatedUser> viewer) {
        var names = taxonomy.names();
        Set<UUID> liked = viewer.isEmpty() || rows.isEmpty()
                ? Set.of()
                : likes.findLikedAmong(viewer.get().id(), rows.stream().map(VehicleAd::getId).toList());
        return new Cards(rows.stream()
                .map(ad -> AdViews.card(ad, names, media, viewer.isPresent() ? liked.contains(ad.getId()) : null))
                .toList());
    }

    private static Optional<UUID> parseUuid(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
