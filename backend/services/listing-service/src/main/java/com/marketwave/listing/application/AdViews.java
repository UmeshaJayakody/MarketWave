package com.marketwave.listing.application;

import com.marketwave.listing.application.TaxonomyService.Names;
import com.marketwave.listing.application.port.SellerDirectory.SellerSummary;
import com.marketwave.listing.application.port.StoreDirectory.StoreRef;
import com.marketwave.listing.domain.AdMedia;
import com.marketwave.listing.domain.Availability;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleFeature;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read models returned by the listing use cases. JPA entities never leave the service layer. */
public final class AdViews {

    private AdViews() {
    }

    public record PhotoView(UUID id, String view, String status, String thumbUrl, String mediumUrl, String largeUrl,
                            Integer width, Integer height, int sortOrder) {
    }

    public record Vehicle(int categoryId, String category, int brandId, String brand, int modelId, String model,
                          Integer bodyTypeId, String bodyType, int manufactureYear, Integer registrationYear,
                          Integer mileageKm, String fuelType, String transmission, String condition, Integer engineCc,
                          String color, List<TaxonomyService.Option> features) {
    }

    /** Compact form for grids and lists. */
    public record AdCard(UUID id, String slug, String status, String title, BigDecimal price, String currency,
                         boolean negotiable, String brand, String model, int manufactureYear, Integer mileageKm,
                         String fuelType, String transmission, String condition, String city, String country,
                         String coverImageUrl, long photoCount, int likeCount, Boolean likedByMe, UUID storeId,
                         Instant publishedAt, Availability availability) {
    }

    /** The public ad page. */
    public record AdDetail(UUID id, String slug, String status, String title, String description, Vehicle vehicle,
                           BigDecimal price, String currency, boolean negotiable, String country, String city,
                           BigDecimal latitude, BigDecimal longitude, String contactPhone, List<PhotoView> photos,
                           SellerSummary seller, UUID ownerId, UUID storeId, StoreRef store, int likeCount,
                           int viewCount, Boolean likedByMe, Instant publishedAt, Instant soldAt,
                           Availability availability) {
    }

    /** What the owner sees in "My ads" and the editor, including moderation state. */
    public record OwnerAd(UUID id, String slug, String status, String title, String description, Vehicle vehicle,
                          BigDecimal price, String currency, boolean negotiable, String country, String city,
                          BigDecimal latitude, BigDecimal longitude, String contactPhone, boolean showPhone,
                          List<PhotoView> photos, List<String> moderationFlags, String rejectionReason,
                          boolean pausedBySystem, int likeCount, int viewCount, Instant createdAt,
                          Instant submittedAt, Instant publishedAt, Instant expiresAt, Instant soldAt, UUID storeId,
                          Long version, Availability availability) {
    }

    static PhotoView photo(AdMedia media, MediaProperties storage) {
        return new PhotoView(media.getId(), media.getView().name(), media.getStatus().name(),
                storage.publicUrl(media.getThumbKey()), storage.publicUrl(media.getMediumKey()),
                storage.publicUrl(media.getLargeKey()), media.getWidth(), media.getHeight(), media.getSortOrder());
    }

    static List<PhotoView> readyPhotos(VehicleAd ad, MediaProperties storage) {
        return ad.getMedia().stream().filter(AdMedia::isReady).map(media -> photo(media, storage)).toList();
    }

    static Vehicle vehicle(VehicleAd ad, Names names) {
        var bodyType = ad.getBodyTypeId() == null ? null : names.bodyTypes().get(ad.getBodyTypeId());
        return new Vehicle(ad.getCategoryId(), names.categories().get(ad.getCategoryId()).name(),
                ad.getBrandId(), names.brands().get(ad.getBrandId()).name(),
                ad.getModelId(), names.models().get(ad.getModelId()).name(),
                ad.getBodyTypeId(), bodyType == null ? null : bodyType.name(),
                ad.getManufactureYear(), ad.getRegistrationYear(), ad.getMileageKm(),
                ad.getFuelType() == null ? null : ad.getFuelType().name(),
                ad.getTransmission() == null ? null : ad.getTransmission().name(),
                ad.getCondition().name(), ad.getEngineCc(), ad.getColor(),
                ad.getFeatures().stream()
                        .map(VehicleFeature::fromKey)
                        .flatMap(Optional::stream)
                        .map(feature -> new TaxonomyService.Option(feature.name(), feature.label()))
                        .toList());
    }

    static AdCard card(VehicleAd ad, Names names, MediaProperties storage, Boolean likedByMe) {
        String cover = ad.coverPhoto().map(media -> storage.publicUrl(media.getMediumKey())).orElse(null);
        return new AdCard(ad.getId(), ad.getSlug(), ad.getStatus().name(), ad.getTitle(), ad.getPrice(), ad.getCurrency(),
                ad.isNegotiable(), names.brands().get(ad.getBrandId()).name(), names.models().get(ad.getModelId()).name(),
                ad.getManufactureYear(), ad.getMileageKm(),
                ad.getFuelType() == null ? null : ad.getFuelType().name(),
                ad.getTransmission() == null ? null : ad.getTransmission().name(),
                ad.getCondition().name(), ad.getCity(), ad.getCountry(), cover, ad.readyPhotoCount(),
                ad.getLikeCount(), likedByMe, ad.getStoreId(), ad.getPublishedAt(), ad.getAvailability());
    }

    static AdDetail detail(VehicleAd ad, Names names, MediaProperties storage, SellerSummary seller, StoreRef store,
                           Boolean likedByMe) {
        return new AdDetail(ad.getId(), ad.getSlug(), ad.getStatus().name(), ad.getTitle(), ad.getDescription(),
                vehicle(ad, names), ad.getPrice(), ad.getCurrency(), ad.isNegotiable(), ad.getCountry(), ad.getCity(),
                ad.getLatitude(), ad.getLongitude(), ad.isShowPhone() ? ad.getContactPhone() : null,
                readyPhotos(ad, storage), seller, ad.getOwnerId(), ad.getStoreId(), store, ad.getLikeCount(),
                ad.getViewCount(), likedByMe, ad.getPublishedAt(), ad.getSoldAt(), ad.getAvailability());
    }

    static OwnerAd owner(VehicleAd ad, Names names, MediaProperties storage) {
        return new OwnerAd(ad.getId(), ad.getSlug(), ad.getStatus().name(), ad.getTitle(), ad.getDescription(),
                vehicle(ad, names), ad.getPrice(), ad.getCurrency(), ad.isNegotiable(), ad.getCountry(), ad.getCity(),
                ad.getLatitude(), ad.getLongitude(), ad.getContactPhone(), ad.isShowPhone(),
                ad.getMedia().stream().map(media -> photo(media, storage)).toList(),
                ad.getModerationFlags(), ad.getRejectionReason(), ad.isPausedBySystem(), ad.getLikeCount(),
                ad.getViewCount(), ad.getCreatedAt(), ad.getSubmittedAt(), ad.getPublishedAt(), ad.getExpiresAt(),
                ad.getSoldAt(), ad.getStoreId(), ad.getVersion(), ad.getAvailability());
    }
}
