package com.marketwave.site.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.util.UUID;

/**
 * Events on {@code marketwave.site.events}, keyed by store ID. listing-service keeps a local
 * copy of who may post ads for which store from these (no synchronous call on ad creation).
 */
public sealed interface SiteEvent extends DomainEvent permits StoreCreated, StoreUpdated, SitePublished {

    UUID storeId();

    @Override
    default String aggregateType() {
        return "store";
    }

    @Override
    default String aggregateId() {
        return storeId().toString();
    }
}
