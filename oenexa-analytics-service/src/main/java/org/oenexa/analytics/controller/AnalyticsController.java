package org.oenexa.analytics.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.analytics.dto.*;
import org.oenexa.analytics.service.AnalyticsService;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController() {
        this.analyticsService = null;
    }

    @GetMapping("/platform")
    public ResponseEntity<ApiResponse<PlatformMetricsResponse>> getPlatformMetrics() {
        PlatformMetricsResponse response = analyticsService.getPlatformMetrics();
        return ResponseEntity.ok(ApiResponse.success("Platform metrics retrieved", response));
    }

    @GetMapping("/volume")
    public ResponseEntity<ApiResponse<List<TradingVolumeMetricsResponse>>> getTradingVolumeMetrics() {
        List<TradingVolumeMetricsResponse> response = analyticsService.getTradingVolumeMetrics();
        return ResponseEntity.ok(ApiResponse.success("Trading volume metrics retrieved", response));
    }

    @GetMapping("/volume/{symbol}")
    public ResponseEntity<ApiResponse<TradingVolumeMetricsResponse>> getTradingVolumeBySymbol(
            @PathVariable("symbol") String symbol
    ) {
        TradingVolumeMetricsResponse response = analyticsService.getTradingVolumeBySymbol(symbol);
        return ResponseEntity.ok(ApiResponse.success("Symbol trading volume retrieved", response));
    }

    @GetMapping("/revenue")
    public ResponseEntity<ApiResponse<RevenueMetricsResponse>> getRevenueMetrics(
            @RequestParam(value = "period", required = false) String period
    ) {
        RevenueMetricsResponse response = analyticsService.getRevenueMetrics(period);
        return ResponseEntity.ok(ApiResponse.success("Revenue metrics retrieved", response));
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<AnalyticsOverviewResponse>> getAnalyticsOverview() {
        AnalyticsOverviewResponse response = analyticsService.getAnalyticsOverview();
        return ResponseEntity.ok(ApiResponse.success("Analytics overview retrieved", response));
    }

    @PostMapping("/ingest/trade")
    public ResponseEntity<ApiResponse<TradingVolumeMetricsResponse>> ingestTrade(
            @Valid @RequestBody IngestTradeEventRequest request
    ) {
        TradingVolumeMetricsResponse response = analyticsService.ingestTrade(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Trade metrics ingested successfully", response));
    }

    @PostMapping("/ingest/revenue")
    public ResponseEntity<ApiResponse<RevenueMetricsResponse>> ingestRevenue(
            @Valid @RequestBody IngestRevenueEventRequest request
    ) {
        RevenueMetricsResponse response = analyticsService.ingestRevenue(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Revenue metrics ingested successfully", response));
    }
}
