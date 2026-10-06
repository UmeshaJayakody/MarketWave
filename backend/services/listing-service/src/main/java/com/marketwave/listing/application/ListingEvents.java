package com.marketwave.listing.application;

import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.listing.application.TaxonomyService.Names;
import com.marketwave.listing.domain.AdMedia;
import com.marketwave.listing.domain.AdStatus;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.event.ListingPublished;
import com.marketwave.listing.domain.event.ListingRejected;
import com.marketwave.listing.domain.event.ListingRemoved;
import com.marketwave.listing.domain.event.ListingSnapshot;
import com.marketwave.listing.domain.event.ListingSubmitted;
import com.marketwave.listing.domain.event.ListingUnpublished;
import com.marketwave.listing.domain.event.ListingUpdated;
import org.springframework.stereotype.Component;

/**
 * Publishes listing events through the outbox (inside the caller's transaction) with a full
 * snapshot, so read models never need to call back into this service.
 */
@Component
public class ListingEvents {

    private final DomainEventPublisher publisher;
    private final TaxonomyService taxonomy;
    private final MediaProperties media;

    public ListingEvents(DomainEventPublisher publisher, TaxonomyService taxonomy, MediaProperties media) {
        this.publisher = publisher;
        this.taxonomy = taxonomy;
        this.media = media;
    }

    public void submitted(VehicleAd ad, boolean renewal) {
        publisher.publish(Topics.LISTING_EVENTS, new ListingSubmitted(ad.getId(), ad.getOwnerId(), ad.getStoreId(),
                ad.getCategoryId(), ad.getCountry(), renewal));
    }

    /** @param cause one of the {@link ListingPublished} constants */
    public void published(VehicleAd ad, String cause) {
        publisher.publish(Topics.LISTING_EVENTS, new ListingPublished(ad.getId(), snapshot(ad), cause));
    }

    public void rejected(VehicleAd ad, String reason) {
        publisher.publish(Topics.LISTING_EVENTS, new ListingRejected(ad.getId(), ad.getOwnerId(), ad.getTitle(), reason));
    }

    /** Only live ads are in read models, so changes to anything else are not announced. */
    public void updatedIfLive(VehicleAd ad) {
        if (ad.getStatus() == AdStatus.ACTIVE) {
            publisher.publish(Topics.LISTING_EVENTS, new ListingUpdated(ad.getId(), snapshot(ad)));
        }
    }

    public void unpublished(VehicleAd ad, String reason) {
        publisher.publish(Topics.LISTING_EVENTS,
                new ListingUnpublished(ad.getId(), ad.getStatus().name(), reason, ad.getOwnerId(), ad.getTitle()));
    }

    /** Withdrawn or deleted by its owner. */
    public void removed(VehicleAd ad, AdStatus previousStatus, String reason) {
        publisher.publish(Topics.LISTING_EVENTS,
                new ListingRemoved(ad.getId(), ad.getOwnerId(), previousStatus.name(), reason, ad.getTitle(), false));
    }

    /** Taken down by a moderator; {@code reason} is shown to the seller. */
    public void takenDown(VehicleAd ad, AdStatus previousStatus, String reason) {
        publisher.publish(Topics.LISTING_EVENTS,
                new ListingRemoved(ad.getId(), ad.getOwnerId(), previousStatus.name(), reason, ad.getTitle(), true));
    }

    ListingSnapshot snapshot(VehicleAd ad) {
        Names names = taxonomy.names();
        var category = names.categories().get(ad.getCategoryId());
        var brand = names.brands().get(ad.getBrandId());
        var model = names.models().get(ad.getModelId());
        var bodyType = ad.getBodyTypeId() == null ? null : names.bodyTypes().get(ad.getBodyTypeId());
        var photos = ad.getMedia().stream().filter(AdMedia::isReady).toList();
        var availability = ad.getAvailability();
        return new ListingSnapshot(
                ad.getId(), ad.getSlug(), ad.getOwnerId(), ad.getStoreId(), ad.getStatus().name(),
                ad.getTitle(), ad.getDescription(),
                ad.getCategoryId(), category.slug(), category.name(),
                ad.getBrandId(), brand.slug(), brand.name(),
                ad.getModelId(), model.slug(), model.name(),
                ad.getBodyTypeId(), bodyType == null ? null : bodyType.slug(), bodyType == null ? null : bodyType.name(),
                ad.getManufactureYear(), ad.getRegistrationYear(), ad.getMileageKm(),
                ad.getFuelType() == null ? null : ad.getFuelType().name(),
                ad.getTransmission() == null ? null : ad.getTransmission().name(),
                ad.getCondition().name(), ad.getEngineCc(), ad.getColor(), ad.getFeatures(),
                ad.getPrice(), ad.getCurrency(), ad.isNegotiable(), ad.getCountry(), ad.getCity(),
                ad.getLatitude(), ad.getLongitude(),
                photos.isEmpty() ? null : media.publicUrl(photos.getFirst().getMediumKey()),
                photos.stream().map(photo -> media.publicUrl(photo.getLargeKey())).toList(),
                ad.getPublishedAt(), ad.getExpiresAt(),
                availability.type().name(),
                availability.expectedArrival() == null ? null : availability.expectedArrival().toString(),
                availability.originCountry());
    }
}
