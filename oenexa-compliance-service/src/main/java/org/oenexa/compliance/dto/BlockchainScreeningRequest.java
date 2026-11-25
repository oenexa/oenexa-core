package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;

public record BlockchainScreeningRequest(
    @NotBlank(message = "Wallet address is required")
    String walletAddress,

    @NotBlank(message = "Network is required")
    String network,

    String assetSymbol,
    BigDecimal amount,
    BigDecimal usdValue,

    boolean checkMixerExposure,
    boolean checkDarknetExposure,
    boolean checkSanctionExposure,
    boolean checkRansomwareExposure,
    String customerId
) {
    public BlockchainScreeningRequest(
            String walletAddress,
            String network,
            boolean checkMixerExposure,
            boolean checkDarknetExposure,
            boolean checkSanctionExposure
    ) {
        this(walletAddress, network, "ETH", BigDecimal.ZERO, BigDecimal.ZERO, checkMixerExposure, checkDarknetExposure, checkSanctionExposure, false, null);
    }
}
