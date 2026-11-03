package org.oenexa.analytics.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsOverviewResponse {
    private PlatformMetricsResponse platformSummary;
    private List<TradingVolumeMetricsResponse> topVolumeSymbols;
    private RevenueMetricsResponse revenueSummary;
}
