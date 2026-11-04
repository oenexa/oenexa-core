package org.oenexa.common.constant;

public enum KycLevel {
    LEVEL_1("Basic Verification", 500.0),
    LEVEL_2("Identity Verified", 25000.0),
    LEVEL_3("Address Verified", 100000.0),
    LEVEL_4("Enhanced Due Diligence", 1000000.0),
    LEVEL_5("Institutional Verification", Double.MAX_VALUE);

    private final String description;
    private final double dailyLimitUsd;

    KycLevel(String description, double dailyLimitUsd) {
        this.description = description;
        this.dailyLimitUsd = dailyLimitUsd;
    }

    public String getDescription() {
        return description;
    }

    public double getDailyLimitUsd() {
        return dailyLimitUsd;
    }
}
