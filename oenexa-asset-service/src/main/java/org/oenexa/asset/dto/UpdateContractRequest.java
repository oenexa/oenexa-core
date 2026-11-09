package org.oenexa.asset.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateContractRequest {
    @NotBlank
    private String networkId;

    @NotBlank
    private String contractAddress;

    @NotBlank
    private String tokenStandard; // ERC20, TRC20, BEP20, SPL, NATIVE

    private Integer decimals;
    private Boolean isVerified;
}
