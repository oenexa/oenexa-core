package org.oenexa.analytics.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.analytics.dto.*;
import org.oenexa.analytics.repository.fake.InMemoryPlatformMetricRepository;
import org.oenexa.analytics.repository.fake.InMemoryRevenueMetricRepository;
import org.oenexa.analytics.repository.fake.InMemoryTradingVolumeMetricRepository;
import org.oenexa.analytics.service.impl.AnalyticsServiceImpl;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AnalyticsController BDD Test Suite - Zero Mockito")
class AnalyticsControllerTest {

    private AnalyticsController controller;
    private AnalyticsServiceImpl analyticsService;

    @BeforeEach
    void setUp() {
        InMemoryPlatformMetricRepository platformRepo = new InMemoryPlatformMetricRepository();
        InMemoryTradingVolumeMetricRepository volumeRepo = new InMemoryTradingVolumeMetricRepository();
        InMemoryRevenueMetricRepository revenueRepo = new InMemoryRevenueMetricRepository();
        analyticsService = new AnalyticsServiceImpl(platformRepo, volumeRepo, revenueRepo);
        controller = new AnalyticsController(analyticsService);
    }

    @Test
    @DisplayName("Given default constructor, When instantiated, Then controller is not null")
    void testDefaultConstructor() {
        AnalyticsController defaultController = new AnalyticsController();
        assertNotNull(defaultController);
    }

    @Test
    @DisplayName("Given platform metrics requested, When getPlatformMetrics called, Then return 200 OK with ApiResponse")
    void testGetPlatformMetricsEndpoint() {
        ResponseEntity<ApiResponse<PlatformMetricsResponse>> response = controller.getPlatformMetrics();

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Platform metrics retrieved", response.getBody().getMessage());
        assertNotNull(response.getBody().getData());
    }

    @Test
    @DisplayName("Given volume metrics requested, When getTradingVolumeMetrics called, Then return 200 OK with list")
    void testGetTradingVolumeMetricsEndpoint() {
        ResponseEntity<ApiResponse<List<TradingVolumeMetricsResponse>>> response = controller.getTradingVolumeMetrics();

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
    }

    @Test
    @DisplayName("Given valid trade ingest request, When ingestTrade called, Then return 201 CREATED with ApiResponse")
    void testIngestTradeEndpoint() {
        IngestTradeEventRequest request = IngestTradeEventRequest.builder()
                .symbol("ETH/USDT")
                .price(new BigDecimal("3400.00"))
                .quantity(new BigDecimal("5.0"))
                .fee(new BigDecimal("17.00"))
                .feeCurrency("USDT")
                .build();

        ResponseEntity<ApiResponse<TradingVolumeMetricsResponse>> response = controller.ingestTrade(request);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Trade metrics ingested successfully", response.getBody().getMessage());

        TradingVolumeMetricsResponse data = response.getBody().getData();
        assertNotNull(data);
        assertEquals("ETH/USDT", data.getSymbol());
        assertEquals(new BigDecimal("3400.00"), data.getLastPrice());

        // Now query by symbol endpoint
        ResponseEntity<ApiResponse<TradingVolumeMetricsResponse>> bySymbol = controller.getTradingVolumeBySymbol("ETH/USDT");
        assertNotNull(bySymbol);
        assertEquals(HttpStatus.OK, bySymbol.getStatusCode());
        assertEquals("ETH/USDT", bySymbol.getBody().getData().getSymbol());
    }

    @Test
    @DisplayName("Given valid revenue ingest request, When ingestRevenue called, Then return 201 CREATED with ApiResponse")
    void testIngestRevenueEndpoint() {
        IngestRevenueEventRequest request = IngestRevenueEventRequest.builder()
                .source("TRADING_FEE")
                .amount(new BigDecimal("5000.00"))
                .period("2026-11")
                .build();

        ResponseEntity<ApiResponse<RevenueMetricsResponse>> response = controller.ingestRevenue(request);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Revenue metrics ingested successfully", response.getBody().getMessage());

        RevenueMetricsResponse data = response.getBody().getData();
        assertNotNull(data);
        assertEquals("2026-11", data.getPeriod());
        assertEquals(new BigDecimal("5000.00"), data.getTradingFeeRevenue());

        // Now query revenue endpoint
        ResponseEntity<ApiResponse<RevenueMetricsResponse>> queryResp = controller.getRevenueMetrics("2026-11");
        assertNotNull(queryResp);
        assertEquals(HttpStatus.OK, queryResp.getStatusCode());
        assertEquals("2026-11", queryResp.getBody().getData().getPeriod());
    }

    @Test
    @DisplayName("Given overview requested, When getAnalyticsOverview called, Then return 200 OK with combined summary")
    void testGetAnalyticsOverviewEndpoint() {
        ResponseEntity<ApiResponse<AnalyticsOverviewResponse>> response = controller.getAnalyticsOverview();

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertNotNull(response.getBody().getData().getPlatformSummary());
    }
}
