package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record BlockchainScreeningRequest(
    @NotBlank(message = "Wallet address is required")
    String walletAddress,

    @NotBlank(message = "Network is required")
    String network,

    String assetSymbol,
    Double amount,
    Double usdValue,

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
        this(walletAddress, network, "ETH", 0.0, 0.0, checkMixerExposure, checkDarknetExposure, checkSanctionExposure, false, null);
    }
}
