package org.oenexa.common.constant;

public enum BlockchainRiskCategory {
    LOW(0, 25, "Low Risk - Verified institutions and clean liquidity pools"),
    MEDIUM(26, 60, "Medium Risk - Unclassified P2P or decentralized exchange contracts"),
    HIGH(61, 85, "High Risk - Gambling, non-compliant exchanges, suspicious clusters"),
    CRITICAL(86, 100, "Critical Risk - Mixers, darknet markets, sanctioned addresses, ransomware");

    private final int minScore;
    private final int maxScore;
    private final String description;

    BlockchainRiskCategory(int minScore, int maxScore, String description) {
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

    public static BlockchainRiskCategory fromScore(int score) {
        if (score >= 86) return CRITICAL;
        if (score >= 61) return HIGH;
        if (score >= 26) return MEDIUM;
        return LOW;
    }
}
