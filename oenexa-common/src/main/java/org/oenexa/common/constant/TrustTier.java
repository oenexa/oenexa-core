package org.oenexa.common.constant;

public enum TrustTier {
    TRUSTED(900, 1000, "Trusted - Full access, immediate settlement"),
    LOW_RISK(700, 899, "Low Risk - Standard automated access"),
    MEDIUM_RISK(500, 699, "Medium Risk - Step-up MFA, cooling-off period"),
    HIGH_RISK(300, 499, "High Risk - Automated hold, manual review required"),
    RESTRICTED(0, 299, "Restricted - Total financial freeze, auto-case created");

    private final int minScore;
    private final int maxScore;
    private final String description;

    TrustTier(int minScore, int maxScore, String description) {
        this.minScore = minScore;
        this.maxScore = maxScore;
        this.description = description;
    }

    public int getMinScore() {
        return minScore;
    }

    public int getMaxScore() {
        return maxScore;
    }

    public String getDescription() {
        return description;
    }

    public static TrustTier fromScore(int score) {
        if (score >= 900) return TRUSTED;
        if (score >= 700) return LOW_RISK;
        if (score >= 500) return MEDIUM_RISK;
        if (score >= 300) return HIGH_RISK;
        return RESTRICTED;
    }
}
