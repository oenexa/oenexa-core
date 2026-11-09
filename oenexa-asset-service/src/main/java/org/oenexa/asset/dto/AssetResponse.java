package org.oenexa.asset.dto;

import lombok.*;
import org.oenexa.asset.entity.AssetStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetResponse {
    private Long id;
    private String symbol;
    private String name;
    private String slug;
    private String category;
    private Integer decimals;
    private String iconUrl;
    private String websiteUrl;
    private String whitepaperUrl;
    private String explorerUrl;
    private String projectStatus;
    private String launchDate;
    private String description;
    private String coingeckoId;
    private String coinmarketcapId;
    private AssetStatus depositStatus;
    private AssetStatus withdrawalStatus;
    private AssetStatus tradingStatus;
    private BigDecimal minDeposit;
    private BigDecimal minWithdrawal;
    private BigDecimal maxWithdrawal24h;
    private Boolean isBaseQuote;
    private List<AssetNetworkResponse> networks;
    private List<FeeScheduleResponse> feeSchedules;
    private List<AssetContractResponse> contracts;
    private AssetSupplyResponse supply;
    private CoinMarketStats marketStats;
    private List<ExchangeListingResponse> exchangeListings;
    private List<AssetWalletSupportResponse> walletSupport;
    private Map<String, String> socialLinks;
    private List<String> tags;
    private Integer rank;
    private Instant createdAt;
    private Instant updatedAt;
}
