package org.oenexa.asset.dto;

import lombok.*;
import org.oenexa.asset.entity.AssetStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Deep cryptocurrency profile response including official links, real logos,
 * launch dates, technical description, supported multi-chain networks, and real-time market data.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CoinDetailResponse {
    private Long id;
    private String symbol;
    private String name;
    private Integer decimals;
    private String iconUrl;
    private String websiteUrl;
    private String launchDate;
    private String description;
    private String coingeckoId;

    // Real-time market metrics
    private BigDecimal currentPriceUsd;
    private BigDecimal change24hPercent;
    private BigDecimal high24h;
    private BigDecimal low24h;
    private BigDecimal volume24hUsd;
    private BigDecimal marketCapUsd;
    private BigDecimal circulatingSupply;
    private BigDecimal totalSupply;
    private BigDecimal maxSupply;

    // Exchange operation status
    private AssetStatus depositStatus;
    private AssetStatus withdrawalStatus;
    private AssetStatus tradingStatus;
    private BigDecimal minDeposit;
    private BigDecimal minWithdrawal;
    private BigDecimal maxWithdrawal24h;
    private Boolean isBaseQuote;

    // Supported networks & fee schedules
    private List<AssetNetworkResponse> networks;
    private List<FeeScheduleResponse> feeSchedules;

    private Instant createdAt;
    private Instant updatedAt;
}
