package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record BlockchainScreeningRequest(
    @NotBlank(message = "Wallet address is required")
    String walletAddress,

    @NotBlank(message = "Network is required")
    String network,

    boolean checkMixerExposure,
    boolean checkDarknetExposure,
    boolean checkSanctionExposure
) {}
