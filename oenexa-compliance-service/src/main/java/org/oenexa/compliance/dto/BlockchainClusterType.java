package org.oenexa.compliance.dto;

public enum BlockchainClusterType {
    OFAC_SANCTIONED(100, true, "OFAC Specially Designated Nationals / Sanctioned Cluster"),
    DECENTRALIZED_MIXER(95, true, "Decentralized Anonymizing Mixer / Privacy Pool"),
    DARKNET_MARKET(90, true, "Illicit Darknet Marketplace"),
    RANSOMWARE(98, true, "Ransomware Extortion Address"),
    SCAM_PHISHING(85, true, "Phishing Drainer / Malicious Contract"),
    EXPLOIT_STOLEN_FUNDS(95, true, "Stolen Crypto / Protocol Exploit"),
    HIGH_RISK_EXCHANGE(70, false, "High Risk / Non-Compliant Unlicensed Exchange"),
    GAMBLING(50, false, "Unlicensed On-Chain Gambling"),
    LICENSED_VASP_TIER_1(10, false, "Tier 1 Regulated Virtual Asset Service Provider"),
    DEFI_BLUECHIP(20, false, "Audited Bluechip DeFi Liquidity Protocol"),
    CLEAN_RETAIL(5, false, "Unflagged Personal / Retail Wallet");

    private final int baselineScore;
    private final boolean severeIllicit;
    private final String description;

    BlockchainClusterType(int baselineScore, boolean severeIllicit, String description) {
        this.baselineScore = baselineScore;
        this.severeIllicit = severeIllicit;
        this.description = description;
    }

    public int getBaselineScore() {
        return baselineScore;
    }

    public boolean isSevereIllicit() {
        return severeIllicit;
    }

    public String getDescription() {
        return description;
    }
}
