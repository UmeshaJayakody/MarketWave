package com.marketwave.commerce.application;

import com.marketwave.commerce.application.PricingService.PriceList;
import com.marketwave.commerce.application.PricingService.Terms;
import com.marketwave.commerce.domain.LedgerRepository;
import com.marketwave.commerce.domain.SlotReservation;
import com.marketwave.commerce.domain.SlotReservationRepository;
import com.marketwave.commerce.domain.SlotWallet;
import com.marketwave.commerce.domain.SlotWalletRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What a seller can still post this month, per category, and what is waiting for payment. */
@Service
public class EntitlementService {

    public record CategoryEntitlement(int categoryId, int freeAdsPerMonth, long freeUsed, int credits,
                                      BigDecimal slotPrice, String currency, List<UUID> waitingAds) {
    }

    /**
     * @param defaults   terms for categories not listed (nothing used, no credits)
     * @param categories every category with its own terms, usage, credits or waiting ads
     */
    public record Summary(String country, LocalDate month, Terms defaults, List<CategoryEntitlement> categories) {
    }

    public record LedgerLine(int categoryId, int change, String reason, UUID paymentId, UUID adId, Instant at) {
    }

    private final PricingService pricing;
    private final SlotReservationRepository reservations;
    private final SlotWalletRepository wallets;
    private final LedgerRepository ledger;

    public EntitlementService(PricingService pricing, SlotReservationRepository reservations, SlotWalletRepository wallets,
                              LedgerRepository ledger) {
        this.pricing = pricing;
        this.reservations = reservations;
        this.wallets = wallets;
        this.ledger = ledger;
    }

    @Transactional(readOnly = true)
    public Summary summary(UUID userId, String country) {
        PriceList prices = pricing.priceList(country);
        Map<Integer, Terms> terms = prices.categories().stream().collect(Collectors.toMap(Terms::categoryId, Function.identity()));
        Map<Integer, Long> used = reservations.freeUsageByCategory(userId, prices.month()).stream()
                .collect(Collectors.toMap(SlotReservationRepository.FreeUsage::getCategoryId, SlotReservationRepository.FreeUsage::getUsed));
        Map<Integer, Integer> credits = wallets.findByIdUserId(userId).stream()
                .collect(Collectors.toMap(SlotWallet::categoryId, SlotWallet::credits));
        Map<Integer, List<UUID>> waiting = reservations.findAllWaiting(userId).stream()
                .collect(Collectors.groupingBy(SlotReservation::getCategoryId,
                        Collectors.mapping(SlotReservation::getAdId, Collectors.toList())));

        TreeSet<Integer> categories = new TreeSet<>();
        categories.addAll(terms.keySet());
        categories.addAll(used.keySet());
        categories.addAll(credits.keySet());
        categories.addAll(waiting.keySet());
        List<CategoryEntitlement> rows = categories.stream().map(categoryId -> {
            Terms category = terms.getOrDefault(categoryId, prices.defaults());
            return new CategoryEntitlement(categoryId, category.freeAdsPerMonth(), used.getOrDefault(categoryId, 0L),
                    credits.getOrDefault(categoryId, 0), category.slotPrice(), category.currency(),
                    waiting.getOrDefault(categoryId, List.of()));
        }).toList();
        return new Summary(country, prices.month(), prices.defaults(), rows);
    }

    @Transactional(readOnly = true)
    public List<LedgerLine> statement(UUID userId) {
        return ledger.findByUserIdOrderByCreatedAtDesc(userId, Limit.of(100)).stream()
                .map(entry -> new LedgerLine(entry.getCategoryId(), entry.getChange(), entry.getReason().name(),
                        entry.getPaymentId(), entry.getAdId(), entry.getCreatedAt()))
                .toList();
    }
}
