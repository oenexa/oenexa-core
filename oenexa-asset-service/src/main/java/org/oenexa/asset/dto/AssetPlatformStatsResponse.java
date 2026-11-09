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
public class AssetPlatformStatsResponse {
    private long totalAssets;
    private long activeTradingAssets;
    private long supportedNetworks;
    private long registeredContracts;
    private long activeExchangeListings;
    private BigDecimal totalMarketCapUsd;
    private BigDecimal total24hVolumeUsd;
}
