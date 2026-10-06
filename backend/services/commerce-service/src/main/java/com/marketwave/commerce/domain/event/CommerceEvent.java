package com.marketwave.commerce.domain.event;

import com.marketwave.commons.events.DomainEvent;

/**
 * Events on {@code marketwave.commerce.events}. Slot decisions are keyed by ad (listing-service
 * applies them in order per ad); payment events by person; auction events by auction, pre-order
 * events by registration, and pre-order places by ad.
 */
public sealed interface CommerceEvent extends DomainEvent permits SlotReserved, SlotRejected, PaymentSucceeded,
        PaymentFailed, BidPlaced, AuctionEnded, PreorderRegistered, PreorderStageChanged,
        PreorderDepositRecorded, PreorderCancelled, PreorderRemoved, PreorderMessagePosted, PreorderCapacityChanged {
}
