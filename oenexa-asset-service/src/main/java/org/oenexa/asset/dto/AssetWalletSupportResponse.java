package org.oenexa.asset.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetWalletSupportResponse {
    private String symbol;
    private String networkId;
    private Boolean depositEnabled;
    private Boolean withdrawalEnabled;
    private Boolean tradingEnabled;
    private Boolean memoRequired;
    private Integer minConfirmations;
    private BigDecimal withdrawalFee;
}
