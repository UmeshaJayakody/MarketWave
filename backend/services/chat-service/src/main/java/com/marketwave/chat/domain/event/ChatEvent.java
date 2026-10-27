package com.marketwave.chat.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.util.UUID;

/** Events on {@code marketwave.chat.events}, keyed by conversation, so one conversation's events stay in order. */
public sealed interface ChatEvent extends DomainEvent permits MessageSent {

    UUID conversationId();

    @Override
    default String aggregateType() {
        return "conversation";
    }

    @Override
    default String aggregateId() {
        return conversationId().toString();
    }
}
