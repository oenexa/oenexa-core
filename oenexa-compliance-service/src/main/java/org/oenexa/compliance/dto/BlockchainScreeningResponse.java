package org.oenexa.compliance.dto;

import org.oenexa.common.constant.BlockchainRiskCategory;

import java.time.LocalDateTime;

public record BlockchainScreeningResponse(
    String screeningId,
    String walletAddress,
    String network,
    int riskScore,
    BlockchainRiskCategory riskCategory,
    ComplianceAction action,
    BlockchainClusterType clusterType,
    double directExposurePct,
    double indirectExposurePct,
    int hopsCount,
    boolean hasMixerExposure,
    boolean hasDarknetExposure,
    boolean hasSanctionExposure,
    boolean hasRansomwareExposure,
    boolean blocked,
    String clusterLabel,
    String exposureBreakdown,
    String auditSignature,
    LocalDateTime screenedAt
) {
    public BlockchainScreeningResponse(
            String screeningId,
            String walletAddress,
            String network,
            int riskScore,
            BlockchainRiskCategory riskCategory,
            boolean hasMixerExposure,
            boolean hasDarknetExposure,
            boolean hasSanctionExposure,
            boolean hasRansomwareExposure,
            boolean blocked,
            String clusterLabel,
            LocalDateTime screenedAt
    ) {
        this(
                screeningId,
                walletAddress,
                network,
                riskScore,
                riskCategory,
                blocked ? ComplianceAction.BLOCK_WITHDRAWAL : ComplianceAction.ALLOW,
                riskCategory == BlockchainRiskCategory.CRITICAL ? BlockchainClusterType.OFAC_SANCTIONED : BlockchainClusterType.CLEAN_RETAIL,
                blocked ? 100.0 : 0.0,
                0.0,
                1,
                hasMixerExposure,
                hasDarknetExposure,
                hasSanctionExposure,
                hasRansomwareExposure,
                blocked,
                clusterLabel,
                "Direct: " + (blocked ? "100.0%" : "0.0%"),
                "SIG-SCREEN-" + Math.abs((screeningId != null ? screeningId : "chain").hashCode()),
                screenedAt
        );
    }
}
