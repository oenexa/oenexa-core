package org.oenexa.withdrawal.dto;

import jakarta.validation.constraints.NotBlank;

public record AddWhitelistRequest(
    @NotBlank String userId,
    @NotBlank String asset,
    @NotBlank String network,
    @NotBlank String address,
    String label
) {}
