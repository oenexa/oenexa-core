package org.oenexa.asset.dto;

import lombok.*;
import org.oenexa.asset.entity.AssetStatus;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetNetworkResponse {
    private Long id;
    private Long assetId;
    private String blockchain;
    private String networkName;
    private String contractAddress;
    private Integer decimals;
    private AssetStatus depositStatus;
    private AssetStatus withdrawalStatus;
    private BigDecimal minDeposit;
    private BigDecimal minWithdrawal;
    private BigDecimal withdrawalFee;
    private Integer confirmationCount;
    private Boolean memoRequired;
    private Long gasLimit;
    private Instant createdAt;
    private Instant updatedAt;
}
