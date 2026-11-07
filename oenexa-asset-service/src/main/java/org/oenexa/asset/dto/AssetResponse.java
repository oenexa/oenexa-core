package org.oenexa.asset.dto;

import lombok.*;
import org.oenexa.asset.entity.AssetStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetResponse {
    private Long id;
    private String symbol;
    private String name;
    private Integer decimals;
    private String iconUrl;
    private String websiteUrl;
    private String launchDate;
    private String description;
    private String coingeckoId;
    private AssetStatus depositStatus;
    private AssetStatus withdrawalStatus;
    private AssetStatus tradingStatus;
    private BigDecimal minDeposit;
    private BigDecimal minWithdrawal;
    private BigDecimal maxWithdrawal24h;
    private Boolean isBaseQuote;
    private List<AssetNetworkResponse> networks;
    private List<FeeScheduleResponse> feeSchedules;
    private Instant createdAt;
    private Instant updatedAt;
}
