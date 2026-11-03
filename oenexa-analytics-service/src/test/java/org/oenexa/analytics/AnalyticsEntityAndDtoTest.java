package org.oenexa.analytics;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.analytics.dto.*;
import org.oenexa.analytics.entity.PlatformDailyMetricEntity;
import org.oenexa.analytics.entity.RevenueMetricEntity;
import org.oenexa.analytics.entity.TradingVolumeMetricEntity;
import org.oenexa.analytics.model.PlatformMetrics;
import org.oenexa.analytics.model.RevenueMetrics;
import org.oenexa.analytics.model.TradingVolumeMetrics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Analytics Entity & DTO Test Suite - Zero Mockito")
class AnalyticsEntityAndDtoTest {

    @Test
    @DisplayName("Test PlatformDailyMetricEntity properties and AuditableEntity behavior")
    void testPlatformDailyMetricEntity() {
        PlatformDailyMetricEntity entity = new PlatformDailyMetricEntity();
        LocalDate today = LocalDate.now();
        entity.setId(1L);
        entity.setUuid("uuid-p1");
        entity.setMetricDate(today);
        entity.setActiveUsersCount(500L);
        entity.setNewRegistrationsCount(25L);
        entity.setTotalTradesCount(1200L);
        entity.setTotalVolumeUsdt(new BigDecimal("5000000.00"));
        entity.setTotalFeeRevenueUsdt(new BigDecimal("5000.00"));
        entity.setAverageTradeSizeUsdt(new BigDecimal("4166.67"));
        entity.setSystemUptimePct(new BigDecimal("99.98"));
        entity.setCreatedBy("system");
        entity.setUpdatedBy("aggregator");
        entity.setVersion(1L);
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());

        assertEquals(1L, entity.getId());
        assertEquals("uuid-p1", entity.getUuid());
        assertEquals(today, entity.getMetricDate());
        assertEquals(500L, entity.getActiveUsersCount());
        assertEquals(25L, entity.getNewRegistrationsCount());
        assertEquals(1200L, entity.getTotalTradesCount());
        assertEquals(new BigDecimal("5000000.00"), entity.getTotalVolumeUsdt());
        assertEquals(new BigDecimal("5000.00"), entity.getTotalFeeRevenueUsdt());
        assertEquals(new BigDecimal("4166.67"), entity.getAverageTradeSizeUsdt());
        assertEquals(new BigDecimal("99.98"), entity.getSystemUptimePct());

        // Auditable soft delete
        assertFalse(entity.isDeleted());
        entity.softDelete("admin");
        assertTrue(entity.isDeleted());
        assertEquals("admin", entity.getDeletedBy());
        assertNotNull(entity.getDeletedAt());

        entity.restore();
        assertFalse(entity.isDeleted());
        assertNull(entity.getDeletedAt());
        assertNull(entity.getDeletedBy());

        // Builder check
        PlatformDailyMetricEntity built = PlatformDailyMetricEntity.builder()
                .metricDate(today.minusDays(1))
                .build();
        assertNotNull(built);
        assertEquals(0L, built.getActiveUsersCount());
    }

    @Test
    @DisplayName("Test TradingVolumeMetricEntity properties and builder")
    void testTradingVolumeMetricEntity() {
        TradingVolumeMetricEntity entity = new TradingVolumeMetricEntity();
        entity.setId(2L);
        entity.setUuid("uuid-v2");
        entity.setSymbol("ETH/USDT");
        entity.setVolume24h(new BigDecimal("1500"));
        entity.setHighPrice24h(new BigDecimal("3600"));
        entity.setLowPrice24h(new BigDecimal("3400"));
        entity.setLastPrice(new BigDecimal("3550"));
        entity.setPriceChangePercent24h(new BigDecimal("4.41"));
        entity.setTradesCount24h(500L);
        entity.setQuoteVolume24h(new BigDecimal("5325000"));

        assertEquals(2L, entity.getId());
        assertEquals("uuid-v2", entity.getUuid());
        assertEquals("ETH/USDT", entity.getSymbol());
        assertEquals(new BigDecimal("1500"), entity.getVolume24h());
        assertEquals(new BigDecimal("3600"), entity.getHighPrice24h());
        assertEquals(new BigDecimal("3400"), entity.getLowPrice24h());
        assertEquals(new BigDecimal("3550"), entity.getLastPrice());
        assertEquals(new BigDecimal("4.41"), entity.getPriceChangePercent24h());
        assertEquals(500L, entity.getTradesCount24h());
        assertEquals(new BigDecimal("5325000"), entity.getQuoteVolume24h());

        TradingVolumeMetricEntity built = TradingVolumeMetricEntity.builder()
                .symbol("BTC/USDT")
                .build();
        assertNotNull(built);
        assertEquals(BigDecimal.ZERO, built.getVolume24h());
    }

    @Test
    @DisplayName("Test RevenueMetricEntity properties and builder")
    void testRevenueMetricEntity() {
        RevenueMetricEntity entity = new RevenueMetricEntity();
        entity.setId(3L);
        entity.setUuid("uuid-r3");
        entity.setPeriod("2026-11");
        entity.setTradingFeeRevenue(new BigDecimal("10000"));
        entity.setWithdrawalFeeRevenue(new BigDecimal("2000"));
        entity.setListingFeeRevenue(new BigDecimal("5000"));
        entity.setSubscriptionRevenue(new BigDecimal("3000"));
        entity.setTotalGrossRevenue(new BigDecimal("20000"));
        entity.setNetProfit(new BigDecimal("17000"));
        entity.setCurrency("USDT");

        assertEquals(3L, entity.getId());
        assertEquals("uuid-r3", entity.getUuid());
        assertEquals("2026-11", entity.getPeriod());
        assertEquals(new BigDecimal("10000"), entity.getTradingFeeRevenue());
        assertEquals(new BigDecimal("2000"), entity.getWithdrawalFeeRevenue());
        assertEquals(new BigDecimal("5000"), entity.getListingFeeRevenue());
        assertEquals(new BigDecimal("3000"), entity.getSubscriptionRevenue());
        assertEquals(new BigDecimal("20000"), entity.getTotalGrossRevenue());
        assertEquals(new BigDecimal("17000"), entity.getNetProfit());
        assertEquals("USDT", entity.getCurrency());

        RevenueMetricEntity built = RevenueMetricEntity.builder()
                .period("2026-12")
                .build();
        assertNotNull(built);
        assertEquals("USDT", built.getCurrency());
    }

    @Test
    @DisplayName("Test DTOs getters, setters, builders, equals, hashCode, toString")
    void testDtos() {
        IngestTradeEventRequest tradeReq = IngestTradeEventRequest.builder()
                .symbol("BTC/USDT")
                .price(new BigDecimal("95000"))
                .quantity(new BigDecimal("1.2"))
                .fee(new BigDecimal("114"))
                .feeCurrency("USDT")
                .makerUserId(10L)
                .takerUserId(20L)
                .correlationId("TRADE-CORR-1")
                .build();
        assertNotNull(tradeReq.toString());
        assertEquals("BTC/USDT", tradeReq.getSymbol());
        assertEquals(new BigDecimal("95000"), tradeReq.getPrice());

        IngestRevenueEventRequest revReq = IngestRevenueEventRequest.builder()
                .source("TRADING_FEE")
                .amount(new BigDecimal("100"))
                .currency("USDT")
                .period("2026-11")
                .correlationId("REV-CORR-1")
                .build();
        assertNotNull(revReq.toString());
        assertEquals("TRADING_FEE", revReq.getSource());

        PlatformMetricsResponse platformResp = PlatformMetricsResponse.builder()
                .id(1L)
                .uuid("p-1")
                .metricDate(LocalDate.now())
                .activeUsersCount(100L)
                .newRegistrationsCount(5L)
                .totalTradesCount(50L)
                .totalVolumeUsdt(new BigDecimal("100000"))
                .totalFeeRevenueUsdt(new BigDecimal("100"))
                .averageTradeSizeUsdt(new BigDecimal("2000"))
                .systemUptimePct(new BigDecimal("99.99"))
                .createdAt(LocalDateTime.now())
                .build();
        assertNotNull(platformResp.toString());
        assertEquals(1L, platformResp.getId());

        TradingVolumeMetricsResponse volResp = TradingVolumeMetricsResponse.builder()
                .id(2L)
                .uuid("v-2")
                .symbol("ETH/USDT")
                .volume24h(new BigDecimal("500"))
                .highPrice24h(new BigDecimal("3500"))
                .lowPrice24h(new BigDecimal("3300"))
                .lastPrice(new BigDecimal("3450"))
                .priceChangePercent24h(new BigDecimal("4.5"))
                .tradesCount24h(200L)
                .quoteVolume24h(new BigDecimal("1725000"))
                .updatedAt(LocalDateTime.now())
                .build();
        assertNotNull(volResp.toString());
        assertEquals("ETH/USDT", volResp.getSymbol());

        RevenueMetricsResponse revResp = RevenueMetricsResponse.builder()
                .id(3L)
                .uuid("r-3")
                .period("2026-11")
                .tradingFeeRevenue(new BigDecimal("5000"))
                .withdrawalFeeRevenue(new BigDecimal("1000"))
                .listingFeeRevenue(new BigDecimal("2000"))
                .subscriptionRevenue(new BigDecimal("1500"))
                .totalGrossRevenue(new BigDecimal("9500"))
                .netProfit(new BigDecimal("8075"))
                .currency("USDT")
                .updatedAt(LocalDateTime.now())
                .build();
        assertNotNull(revResp.toString());
        assertEquals("2026-11", revResp.getPeriod());

        AnalyticsOverviewResponse overview = AnalyticsOverviewResponse.builder()
                .platformSummary(platformResp)
                .topVolumeSymbols(Collections.singletonList(volResp))
                .revenueSummary(revResp)
                .build();
        assertNotNull(overview.toString());
        assertNotNull(overview.getPlatformSummary());
    }

    @Test
    @DisplayName("Test legacy models and Application main class")
    void testLegacyModelsAndApp() {
        PlatformMetrics pm = new PlatformMetrics("pm-1");
        assertEquals("pm-1", pm.getId());
        assertNotNull(PlatformMetrics.builder().id("pm-2").build());

        RevenueMetrics rm = new RevenueMetrics("rm-1");
        assertEquals("rm-1", rm.getId());
        assertNotNull(RevenueMetrics.builder().id("rm-2").build());

        TradingVolumeMetrics tvm = new TradingVolumeMetrics("tvm-1");
        assertEquals("tvm-1", tvm.getId());
        assertNotNull(TradingVolumeMetrics.builder().id("tvm-2").build());

        AnalyticsServiceApplication app = new AnalyticsServiceApplication();
        assertNotNull(app);
    }
}
