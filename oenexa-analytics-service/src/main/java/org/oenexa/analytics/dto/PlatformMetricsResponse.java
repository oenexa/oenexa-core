package org.oenexa.analytics.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformMetricsResponse {
    private Long id;
    private String uuid;
    private LocalDate metricDate;
    private Long activeUsersCount;
    private Long newRegistrationsCount;
    private Long totalTradesCount;
    private BigDecimal totalVolumeUsdt;
    private BigDecimal totalFeeRevenueUsdt;
    private BigDecimal averageTradeSizeUsdt;
    private BigDecimal systemUptimePct;
    private LocalDateTime createdAt;
}
