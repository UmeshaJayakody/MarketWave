package com.marketwave.commerce.application;

import com.marketwave.commerce.domain.LedgerEntry;
import com.marketwave.commerce.domain.LedgerRepository;
import com.marketwave.commerce.domain.PricingRule;
import com.marketwave.commerce.domain.SlotPolicy;
import com.marketwave.commerce.domain.SlotReservation;
import com.marketwave.commerce.domain.SlotReservationRepository;
import com.marketwave.commerce.domain.SlotWallet;
import com.marketwave.commerce.domain.SlotWalletRepository;
import com.marketwave.commerce.domain.event.SlotRejected;
import com.marketwave.commerce.domain.event.SlotReserved;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

/**
 * commerce-service's side of the "post an ad" saga (choreography, no orchestrator):
 * <pre>
 *   ListingSubmitted ─▶ free slot, or a credit ─▶ SlotReserved ─▶ (listing: review, then live)
 *                     └─ neither ─▶ SlotRejected ─▶ (listing: PAYMENT_REQUIRED) ... credits bought ─▶ SlotReserved
 *   ListingPublished (approved) ─▶ slot consumed
 *   ListingRejected / withdrawn / deleted before going live ─▶ slot released (compensation)
 * </pre>
 * Every decision for one person and category runs with their wallet row locked, so two ads
 * submitted at the same moment cannot share the last free slot.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class SlotService {

    private static final Logger log = LoggerFactory.getLogger(SlotService.class);

    private final SlotReservationRepository reservations;
    private final SlotWalletRepository wallets;
    private final LedgerRepository ledger;
    private final PricingService pricing;
    private final DomainEventPublisher events;
    private final Clock clock;

    public SlotService(SlotReservationRepository reservations, SlotWalletRepository wallets, LedgerRepository ledger,
                       PricingService pricing, DomainEventPublisher events, Clock clock) {
        this.reservations = reservations;
        this.wallets = wallets;
        this.ledger = ledger;
        this.pricing = pricing;
        this.events = events;
        this.clock = clock;
    }

    /** ListingSubmitted: find the ad a slot, or tell listing-service it needs paying for. */
    public void submitted(UUID adId, UUID userId, int categoryId, String country) {
        SlotWallet wallet = wallets.lock(userId, categoryId);
        SlotReservation reservation = reservations.findOpen(adId).orElse(null);
        if (reservation != null && reservation.isHeld()) {
            // Submitted again while its slot is still held: the answer has not changed.
            events.publish(Topics.COMMERCE_EVENTS, new SlotReserved(adId, userId, reservation.getSource().name()));
            return;
        }
        if (reservation == null) {
            reservation = reservations.save(new SlotReservation(adId, userId, categoryId, country));
        }
        if (!tryReserve(reservation, wallet)) {
            PricingRule rule = pricing.ruleFor(country, categoryId);
            events.publish(Topics.COMMERCE_EVENTS,
                    new SlotRejected(adId, userId, categoryId, rule.getSlotPrice(), rule.getCurrency()));
        }
    }

    /** The ad went live: its slot is used. */
    public void published(UUID adId) {
        reservations.findOpen(adId).ifPresent(SlotReservation::consume);
    }

    /** The ad will not go live after all (rejected, withdrawn, deleted): give the slot back. */
    public void abandoned(UUID adId) {
        reservations.findOpen(adId).ifPresent(reservation -> {
            SlotWallet wallet = wallets.lock(reservation.getUserId(), reservation.getCategoryId());
            if (reservation.release()) {
                wallet.add(1, clock.instant());
                ledger.save(LedgerEntry.released(reservation.getUserId(), reservation.getCategoryId(), adId, clock.instant()));
            }
            log.debug("Released slot for ad {}", adId);
        });
    }

    /** Credits just arrived: serve the ads waiting for them, oldest first. */
    public void creditsAdded(UUID userId, int categoryId) {
        SlotWallet wallet = wallets.lock(userId, categoryId);
        for (SlotReservation waiting : reservations.findWaiting(userId, categoryId)) {
            if (!tryReserve(waiting, wallet)) {
                return;
            }
        }
    }

    private boolean tryReserve(SlotReservation reservation, SlotWallet wallet) {
        LocalDate month = pricing.currentMonth();
        PricingRule rule = pricing.ruleFor(reservation.getCountry(), reservation.getCategoryId());
        long freeUsed = reservations.countFreeUsed(reservation.getUserId(), reservation.getCategoryId(), month);
        switch (SlotPolicy.decide(rule.getFreeAdsPerMonth(), freeUsed, wallet.credits())) {
            case FREE -> reservation.reserveFree(month);
            case CREDIT -> {
                wallet.take(clock.instant());
                reservation.reserveWithCredit();
                ledger.save(LedgerEntry.reserved(reservation.getUserId(), reservation.getCategoryId(),
                        reservation.getAdId(), clock.instant()));
            }
            case NONE -> {
                return false;
            }
        }
        reservations.saveAndFlush(reservation);
        events.publish(Topics.COMMERCE_EVENTS, new SlotReserved(reservation.getAdId(), reservation.getUserId(),
                reservation.getSource().name()));
        return true;
    }
}
