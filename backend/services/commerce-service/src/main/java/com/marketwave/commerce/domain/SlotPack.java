package com.marketwave.commerce.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** What can be bought: slots for one category, cheaper per slot in bigger packs. */
public enum SlotPack {

    SLOTS_1(1, 0),
    SLOTS_5(5, 10),
    SLOTS_10(10, 20);

    private final int quantity;
    private final int discountPercent;

    SlotPack(int quantity, int discountPercent) {
        this.quantity = quantity;
        this.discountPercent = discountPercent;
    }

    public int quantity() {
        return quantity;
    }

    public int discountPercent() {
        return discountPercent;
    }

    /** The pack's price at a given slot price, rounded to cents. */
    public BigDecimal priceAt(BigDecimal slotPrice) {
        BigDecimal full = slotPrice.multiply(BigDecimal.valueOf(quantity));
        BigDecimal factor = BigDecimal.valueOf(100 - discountPercent).movePointLeft(2);
        return full.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }
}
