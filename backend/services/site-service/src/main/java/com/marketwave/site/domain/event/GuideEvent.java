package com.marketwave.site.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.util.UUID;

/**
 * Reviews & guides on {@code marketwave.site.events}, keyed by guide ID: the assistant keeps
 * its own searchable copy of every published guide from these. They carry the guide's text, so
 * a reader never has to call back for it.
 */
public sealed interface GuideEvent extends DomainEvent permits GuidePublished, GuideWithdrawn {

    UUID guideId();

    @Override
    default String aggregateType() {
        return "guide";
    }

    @Override
    default String aggregateId() {
        return guideId().toString();
    }
}
