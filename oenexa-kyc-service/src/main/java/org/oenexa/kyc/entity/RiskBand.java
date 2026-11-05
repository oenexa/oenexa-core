package org.oenexa.kyc.entity;

public enum RiskBand {
    LOW_RISK(0, 250),
    MEDIUM_RISK(251, 600),
    HIGH_RISK(601, 850),
    PROHIBITED(851, 1000);

    private final int minScore;
    private final int maxScore;

    RiskBand(int minScore, int maxScore) {
        this.minScore = minScore;
        this.maxScore = maxScore;
    }

    public int getMinScore() {
        return minScore;
    }

    public int getMaxScore() {
        return maxScore;
    }

    public static RiskBand fromScore(int score) {
        if (score <= 250) {
            return LOW_RISK;
        } else if (score <= 600) {
            return MEDIUM_RISK;
        } else if (score <= 850) {
            return HIGH_RISK;
        } else {
            return PROHIBITED;
        }
    }
}
