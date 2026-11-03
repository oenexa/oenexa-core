package org.oenexa.analytics.service;

import org.oenexa.analytics.dto.*;

import java.util.List;

public interface AnalyticsService {
    PlatformMetricsResponse getPlatformMetrics();
    List<TradingVolumeMetricsResponse> getTradingVolumeMetrics();
    TradingVolumeMetricsResponse getTradingVolumeBySymbol(String symbol);
    RevenueMetricsResponse getRevenueMetrics(String period);
    AnalyticsOverviewResponse getAnalyticsOverview();
    TradingVolumeMetricsResponse ingestTrade(IngestTradeEventRequest request);
    RevenueMetricsResponse ingestRevenue(IngestRevenueEventRequest request);
}
