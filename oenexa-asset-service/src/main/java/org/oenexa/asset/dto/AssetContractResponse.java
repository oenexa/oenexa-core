package org.oenexa.asset.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetContractResponse {
    private Long id;
    private Long assetId;
    private String symbol;
    private String networkId;
    private String contractAddress;
    private String tokenStandard;
    private Integer decimals;
    private Boolean isVerified;
    private Instant createdAt;
}
