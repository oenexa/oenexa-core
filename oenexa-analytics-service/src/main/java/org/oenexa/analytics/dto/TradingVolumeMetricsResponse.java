package org.oenexa.analytics.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TradingVolumeMetricsResponse {
    private Long id;
    private String uuid;
    private String symbol;
    private BigDecimal volume24h;
    private BigDecimal highPrice24h;
    private BigDecimal lowPrice24h;
    private BigDecimal lastPrice;
    private BigDecimal priceChangePercent24h;
    private Long tradesCount24h;
    private BigDecimal quoteVolume24h;
    private LocalDateTime updatedAt;
}
