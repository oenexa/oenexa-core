package org.oenexa.compliance.dto;

import org.oenexa.common.constant.BlockchainRiskCategory;

import java.time.LocalDateTime;

public record BlockchainScreeningResponse(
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
) {}
