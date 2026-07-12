package com.marketwave.commerce.application;

import com.marketwave.commerce.domain.PricingRule;
import com.marketwave.commerce.domain.PricingRuleRepository;
import com.marketwave.commerce.domain.SlotPack;
import com.marketwave.commons.core.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Prices and free allowances, as rules per country and category that change by month. */
@Service
public class PricingService {

    public record PackPrice(SlotPack pack, int quantity, int discountPercent, BigDecimal price) {
    }

    /** One category's terms this month; {@code categoryId} null is the country's default. */
    public record Terms(Integer categoryId, int freeAdsPerMonth, BigDecimal slotPrice, String currency,
                        List<PackPrice> packs) {
    }

    public record PriceList(String country, LocalDate month, Terms defaults, List<Terms> categories) {
    }

    public record RuleView(UUID id, String country, Integer categoryId, LocalDate effectiveFrom, int freeAdsPerMonth,
                           BigDecimal slotPrice, String currency) {
    }

    public record RuleChange(String country, Integer categoryId, LocalDate effectiveFrom, int freeAdsPerMonth,
                             BigDecimal slotPrice, String currency) {
    }

    private final PricingRuleRepository rules;
    private final Clock clock;

    public PricingService(PricingRuleRepository rules, Clock clock) {
        this.rules = rules;
        this.clock = clock;
    }

    public LocalDate currentMonth() {
        return LocalDate.now(clock.withZone(ZoneOffset.UTC)).withDayOfMonth(1);
    }

    /** The rule for a category this month; every supported country has a default. */
    @Transactional(readOnly = true)
    public PricingRule ruleFor(String country, int categoryId) {
        return rules.findInForce(country, categoryId, currentMonth())
                .orElseThrow(() -> new NotFoundException("Pricing for country", country));
    }

    /** What posting costs in a country this month, for the pricing page and the billing page. */
    @Transactional(readOnly = true)
    public PriceList priceList(String country) {
        LocalDate month = currentMonth();
        Map<Integer, PricingRule> current = new LinkedHashMap<>();
        PricingRule defaults = null;
        for (PricingRule rule : rules.findByCountryOrderByCategoryIdAscEffectiveFromDesc(country)) {
            if (rule.getEffectiveFrom().isAfter(month)) {
                continue;
            }
            if (rule.getCategoryId() == null) {
                if (defaults == null) {
                    defaults = rule;
                }
            } else {
                current.putIfAbsent(rule.getCategoryId(), rule);
            }
        }
        if (defaults == null) {
            throw new NotFoundException("Pricing for country", country);
        }
        return new PriceList(country, month, terms(defaults),
                current.values().stream().map(PricingService::terms).toList());
    }

    @Transactional(readOnly = true)
    public List<RuleView> allRules() {
        return rules.findAllByOrderByCountryAscCategoryIdAscEffectiveFromDesc().stream().map(PricingService::view).toList();
    }

    /** Admins set the terms for a month (now or ahead); the same month is edited in place. */
    @Transactional
    public RuleView setRule(RuleChange change) {
        PricingRule rule = rules.findExact(change.country(), change.categoryId(), change.effectiveFrom())
                .map(existing -> {
                    existing.change(change.freeAdsPerMonth(), change.slotPrice(), change.currency());
                    return existing;
                })
                .orElseGet(() -> rules.save(new PricingRule(change.country(), change.categoryId(), change.effectiveFrom(),
                        change.freeAdsPerMonth(), change.slotPrice(), change.currency())));
        return view(rule);
    }

    static Terms terms(PricingRule rule) {
        List<PackPrice> packs = Arrays.stream(SlotPack.values())
                .sorted(Comparator.comparingInt(SlotPack::quantity))
                .map(pack -> new PackPrice(pack, pack.quantity(), pack.discountPercent(), rule.priceOf(pack)))
                .toList();
        return new Terms(rule.getCategoryId(), rule.getFreeAdsPerMonth(), rule.getSlotPrice(), rule.getCurrency(), packs);
    }

    private static RuleView view(PricingRule rule) {
        return new RuleView(rule.getId(), rule.getCountry(), rule.getCategoryId(), rule.getEffectiveFrom(),
                rule.getFreeAdsPerMonth(), rule.getSlotPrice(), rule.getCurrency());
    }
}
