package org.oenexa.compliance.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FraudRiskTier {
    LOW(0, 299, "Low risk; automated processing permitted"),
    MEDIUM(300, 599, "Medium risk; step-up verification / 2FA required"),
    HIGH(600, 799, "High risk; manual compliance review required"),
    CRITICAL(800, 1000, "Critical risk; immediate account freeze and SAR investigation");

    private final int minScore;
    private final int maxScore;
    private final String description;

    public static FraudRiskTier fromScore(int score) {
        if (score >= 800) {
            return CRITICAL;
        } else if (score >= 600) {
            return HIGH;
        } else if (score >= 300) {
            return MEDIUM;
        } else {
            return LOW;
        }
    }
}
