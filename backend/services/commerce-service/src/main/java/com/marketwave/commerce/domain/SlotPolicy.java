package com.marketwave.commerce.domain;

/**
 * Where a submitted ad's slot comes from: this month's free allowance for its category
 * first, then a paid credit, otherwise none (the seller is asked to pay).
 */
public final class SlotPolicy {

    public enum Decision { FREE, CREDIT, NONE }

    private SlotPolicy() {
    }

    public static Decision decide(int freeAllowance, long freeUsedThisMonth, int credits) {
        if (freeUsedThisMonth < freeAllowance) {
            return Decision.FREE;
        }
        return credits > 0 ? Decision.CREDIT : Decision.NONE;
    }
}
