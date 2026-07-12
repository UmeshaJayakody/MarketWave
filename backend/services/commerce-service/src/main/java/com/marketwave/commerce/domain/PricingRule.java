package com.marketwave.commerce.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Free ads per month and the price of a paid slot, for one country and category (or the
 * country's default when {@code categoryId} is null), from the first day of a month.
 */
@Entity
@Table(name = "pricing_rules")
public class PricingRule extends BaseEntity {

    @Column(name = "country", nullable = false, updatable = false)
    private String country;

    @Column(name = "category_id", updatable = false)
    private Integer categoryId;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private LocalDate effectiveFrom;

    @Column(name = "free_ads_per_month", nullable = false)
    private int freeAdsPerMonth;

    @Column(name = "slot_price", nullable = false)
    private BigDecimal slotPrice;

    @Column(name = "currency", nullable = false)
    private String currency;

    protected PricingRule() {
    }

    public PricingRule(String country, Integer categoryId, LocalDate effectiveFrom, int freeAdsPerMonth,
                       BigDecimal slotPrice, String currency) {
        super(UuidV7.generate());
        if (effectiveFrom.getDayOfMonth() != 1) {
            throw new BadRequestException("INVALID_EFFECTIVE_FROM", "Prices change on the first day of a month");
        }
        this.country = country;
        this.categoryId = categoryId;
        this.effectiveFrom = effectiveFrom;
        change(freeAdsPerMonth, slotPrice, currency);
    }

    public void change(int freeAdsPerMonth, BigDecimal slotPrice, String currency) {
        if (freeAdsPerMonth < 0 || slotPrice == null || slotPrice.signum() <= 0) {
            throw new BadRequestException("INVALID_PRICE", "Free ads cannot be negative and a slot must cost something");
        }
        this.freeAdsPerMonth = freeAdsPerMonth;
        this.slotPrice = slotPrice;
        this.currency = currency;
    }

    public BigDecimal priceOf(SlotPack pack) {
        return pack.priceAt(slotPrice);
    }

    public String getCountry() { return country; }
    public Integer getCategoryId() { return categoryId; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public int getFreeAdsPerMonth() { return freeAdsPerMonth; }
    public BigDecimal getSlotPrice() { return slotPrice; }
    public String getCurrency() { return currency; }
}
