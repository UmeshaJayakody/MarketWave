package com.marketwave.identity.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.util.UUID;

/**
 * Events identity-service publishes on {@code marketwave.identity.events}. Sealed, so a
 * switch over them is checked for exhaustiveness by the compiler. Consumers in other
 * services define their own records for the fields they need.
 */
public sealed interface IdentityEvent extends DomainEvent
        permits UserRegistered, UserEmailVerified, UserProfileUpdated, UserRolesChanged, UserSuspended,
        UserReactivated {

    UUID userId();

    @Override
    default String aggregateType() {
        return "user";
    }

    @Override
    default String aggregateId() {
        return userId().toString();
    }
}
