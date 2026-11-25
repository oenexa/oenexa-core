package org.oenexa.common.constant;

import lombok.Getter;

import java.math.BigDecimal;

@Getter
public enum KycLevel {
    LEVEL_1("Basic Verification", new BigDecimal("500.00")),
    LEVEL_2("Identity Verified", new BigDecimal("25000.00")),
    LEVEL_3("Address Verified", new BigDecimal("100000.00")),
    LEVEL_4("Enhanced Due Diligence", new BigDecimal("1000000.00")),
    LEVEL_5("Institutional Verification", new BigDecimal("100000000.00"));

    private final String description;
    private final BigDecimal dailyLimitUsd;

    KycLevel(String description, BigDecimal dailyLimitUsd) {
        this.description = description;
        this.dailyLimitUsd = dailyLimitUsd;
    }
}
