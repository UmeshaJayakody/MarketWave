package com.marketwave.listing.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.util.UUID;

/**
 * Events on {@code marketwave.listing.events}, keyed by ad ID so each ad's events stay in
 * order. Search projects Published/Updated/Unpublished/Removed into its read model;
 * commerce reserves and releases ad slots on Submitted/Removed; notification-service tells
 * sellers about approvals, rejections, expiry and takedowns.
 */
public sealed interface ListingEvent extends DomainEvent
        permits ListingSubmitted, ListingPublished, ListingUpdated, ListingUnpublished, ListingRemoved,
        ListingRejected {

    UUID adId();

    @Override
    default String aggregateType() {
        return "listing";
    }

    @Override
    default String aggregateId() {
        return adId().toString();
    }
}
