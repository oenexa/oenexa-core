package org.oenexa.kyc.entity;

import java.math.BigDecimal;

public enum KycTier {
    TIER_0_UNVERIFIED(BigDecimal.ZERO, BigDecimal.ZERO, "Unverified - Trading & Withdrawals Restricted"),
    TIER_1_BASIC(new BigDecimal("2000.00"), new BigDecimal("10000.00"), "Basic - Daily $2,000 / Monthly $10,000"),
    TIER_2_VERIFIED(new BigDecimal("50000.00"), new BigDecimal("500000.00"), "Verified - Daily $50,000 / Monthly $500,000"),
    TIER_3_ENHANCED(new BigDecimal("500000.00"), new BigDecimal("5000000.00"), "Enhanced - Daily $500,000 / Monthly $5,000,000"),
    TIER_4_INSTITUTIONAL(new BigDecimal("10000000.00"), new BigDecimal("100000000.00"), "Institutional - Unlimited / Custom Limits");

    private final BigDecimal dailyLimit;
    private final BigDecimal monthlyLimit;
    private final String description;

    KycTier(BigDecimal dailyLimit, BigDecimal monthlyLimit, String description) {
        this.dailyLimit = dailyLimit;
        this.monthlyLimit = monthlyLimit;
        this.description = description;
    }

    public BigDecimal getDailyLimit() {
        return dailyLimit;
    }

    public BigDecimal getMonthlyLimit() {
        return monthlyLimit;
    }

    public String getDescription() {
        return description;
    }
}
