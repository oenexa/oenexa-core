package org.oenexa.analytics.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.analytics.dto.*;
import org.oenexa.analytics.entity.PlatformDailyMetricEntity;
import org.oenexa.analytics.entity.TradingVolumeMetricEntity;
import org.oenexa.analytics.repository.fake.InMemoryPlatformMetricRepository;
import org.oenexa.analytics.repository.fake.InMemoryRevenueMetricRepository;
import org.oenexa.analytics.repository.fake.InMemoryTradingVolumeMetricRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AnalyticsServiceImpl Test Suite - Zero Mockito")
class AnalyticsServiceImplTest {

    private InMemoryPlatformMetricRepository platformRepo;
    private InMemoryTradingVolumeMetricRepository volumeRepo;
    private InMemoryRevenueMetricRepository revenueRepo;
    private AnalyticsServiceImpl analyticsService;

    @BeforeEach
    void setUp() {
        platformRepo = new InMemoryPlatformMetricRepository();
        volumeRepo = new InMemoryTradingVolumeMetricRepository();
        revenueRepo = new InMemoryRevenueMetricRepository();
        analyticsService = new AnalyticsServiceImpl(platformRepo, volumeRepo, revenueRepo);
    }

    @Test
    @DisplayName("Given default constructor with null repos, When called, Then handle null gracefully")
    void testDefaultConstructor() {
        AnalyticsServiceImpl defaultService = new AnalyticsServiceImpl();
        assertNotNull(defaultService);
        assertNotNull(defaultService.getPlatformMetrics());
        assertTrue(defaultService.getTradingVolumeMetrics().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> defaultService.getTradingVolumeBySymbol("BTC/USDT"));
        assertNotNull(defaultService.getRevenueMetrics("2026-11"));
        assertNotNull(defaultService.getAnalyticsOverview());
        assertThrows(IllegalArgumentException.class, () -> defaultService.ingestTrade(null));
        assertThrows(IllegalArgumentException.class, () -> defaultService.ingestRevenue(null));
        assertNotNull(defaultService.ingestTrade(IngestTradeEventRequest.builder().symbol("BTC/USDT").price(new BigDecimal("50000")).quantity(new BigDecimal("1.0")).build()));
        assertNotNull(defaultService.ingestRevenue(IngestRevenueEventRequest.builder().source("TRADING").amount(new BigDecimal("100")).build()));
    }

    @Test
    @DisplayName("Given invalid IngestTradeEventRequest, When ingestTrade called, Then throw IllegalArgumentException")
    void testIngestTrade_Validation() {
        assertThrows(IllegalArgumentException.class, () -> analyticsService.ingestTrade(null));

        IngestTradeEventRequest blankSymbol = IngestTradeEventRequest.builder()
                .symbol("   ")
                .price(new BigDecimal("50000"))
                .quantity(new BigDecimal("1.0"))
                .build();
        assertThrows(IllegalArgumentException.class, () -> analyticsService.ingestTrade(blankSymbol));

        IngestTradeEventRequest invalidPrice = IngestTradeEventRequest.builder()
                .symbol("BTC/USDT")
                .price(new BigDecimal("-100"))
                .quantity(new BigDecimal("1.0"))
                .build();
        assertThrows(IllegalArgumentException.class, () -> analyticsService.ingestTrade(invalidPrice));

        IngestTradeEventRequest zeroQuantity = IngestTradeEventRequest.builder()
                .symbol("BTC/USDT")
                .price(new BigDecimal("50000"))
                .quantity(BigDecimal.ZERO)
                .build();
        assertThrows(IllegalArgumentException.class, () -> analyticsService.ingestTrade(zeroQuantity));
    }

    @Test
    @DisplayName("Given valid trade ingest requests, When processed, Then update 24h symbol metrics and daily platform metrics")
    void testIngestTrade_Success() {
        // First trade
        IngestTradeEventRequest trade1 = IngestTradeEventRequest.builder()
                .symbol("BTC/USDT")
                .price(new BigDecimal("90000.00"))
                .quantity(new BigDecimal("2.0"))
                .fee(new BigDecimal("180.00"))
                .feeCurrency("USDT")
                .build();

        TradingVolumeMetricsResponse resp1 = analyticsService.ingestTrade(trade1);

        assertNotNull(resp1);
        assertEquals("BTC/USDT", resp1.getSymbol());
        assertEquals(new BigDecimal("2.0"), resp1.getVolume24h());
        assertEquals(new BigDecimal("180000.0000"), resp1.getQuoteVolume24h().setScale(4));
        assertEquals(new BigDecimal("90000.00"), resp1.getLastPrice());
        assertEquals(new BigDecimal("90000.00"), resp1.getHighPrice24h());
        assertEquals(new BigDecimal("90000.00"), resp1.getLowPrice24h());
        assertEquals(1L, resp1.getTradesCount24h());

        // Second trade: higher price
        IngestTradeEventRequest trade2 = IngestTradeEventRequest.builder()
                .symbol("BTC/USDT")
                .price(new BigDecimal("95000.00"))
                .quantity(new BigDecimal("1.0"))
                .fee(new BigDecimal("95.00"))
                .build();

        TradingVolumeMetricsResponse resp2 = analyticsService.ingestTrade(trade2);
        assertEquals(new BigDecimal("3.0"), resp2.getVolume24h());
        assertEquals(new BigDecimal("95000.00"), resp2.getHighPrice24h());
        assertEquals(new BigDecimal("90000.00"), resp2.getLowPrice24h());
        assertEquals(new BigDecimal("95000.00"), resp2.getLastPrice());
        assertEquals(2L, resp2.getTradesCount24h());
        assertTrue(resp2.getPriceChangePercent24h().compareTo(BigDecimal.ZERO) > 0);

        // Third trade: lower price
        IngestTradeEventRequest trade3 = IngestTradeEventRequest.builder()
                .symbol("BTC/USDT")
                .price(new BigDecimal("88000.00"))
                .quantity(new BigDecimal("0.5"))
                .fee(new BigDecimal("44.00"))
                .build();

        TradingVolumeMetricsResponse resp3 = analyticsService.ingestTrade(trade3);
        assertEquals(new BigDecimal("88000.00"), resp3.getLowPrice24h());
        assertEquals(new BigDecimal("88000.00"), resp3.getLastPrice());
        assertEquals(3L, resp3.getTradesCount24h());

        // Platform daily metrics verification
        PlatformMetricsResponse platformMetrics = analyticsService.getPlatformMetrics();
        assertNotNull(platformMetrics);
        assertEquals(3L, platformMetrics.getTotalTradesCount());
        assertTrue(platformMetrics.getTotalVolumeUsdt().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(platformMetrics.getTotalFeeRevenueUsdt().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(platformMetrics.getAverageTradeSizeUsdt().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("Given invalid IngestRevenueEventRequest, When ingestRevenue called, Then throw IllegalArgumentException")
    void testIngestRevenue_Validation() {
        assertThrows(IllegalArgumentException.class, () -> analyticsService.ingestRevenue(null));

        IngestRevenueEventRequest blankSource = IngestRevenueEventRequest.builder()
                .source("   ")
                .amount(new BigDecimal("100"))
                .build();
        assertThrows(IllegalArgumentException.class, () -> analyticsService.ingestRevenue(blankSource));

        IngestRevenueEventRequest negativeAmount = IngestRevenueEventRequest.builder()
                .source("TRADING_FEE")
                .amount(new BigDecimal("-50"))
                .build();
        assertThrows(IllegalArgumentException.class, () -> analyticsService.ingestRevenue(negativeAmount));
    }

    @Test
    @DisplayName("Given revenue events across various sources, When ingested, Then aggregate gross revenue and calculate 85% net profit")
    void testIngestRevenue_Success() {
        IngestRevenueEventRequest r1 = IngestRevenueEventRequest.builder()
                .source("TRADING_FEE")
                .amount(new BigDecimal("1000.00"))
                .period("2026-11")
                .build();

        IngestRevenueEventRequest r2 = IngestRevenueEventRequest.builder()
                .source("WITHDRAWAL_FEE")
                .amount(new BigDecimal("200.00"))
                .period("2026-11")
                .build();

        IngestRevenueEventRequest r3 = IngestRevenueEventRequest.builder()
                .source("LISTING_FEE")
                .amount(new BigDecimal("500.00"))
                .period("2026-11")
                .build();

        IngestRevenueEventRequest r4 = IngestRevenueEventRequest.builder()
                .source("SUBSCRIPTION")
                .amount(new BigDecimal("300.00"))
                .period("2026-11")
                .build();

        analyticsService.ingestRevenue(r1);
        analyticsService.ingestRevenue(r2);
        analyticsService.ingestRevenue(r3);
        RevenueMetricsResponse resp = analyticsService.ingestRevenue(r4);

        assertNotNull(resp);
        assertEquals("2026-11", resp.getPeriod());
        assertEquals(new BigDecimal("1000.00"), resp.getTradingFeeRevenue());
        assertEquals(new BigDecimal("200.00"), resp.getWithdrawalFeeRevenue());
        assertEquals(new BigDecimal("500.00"), resp.getListingFeeRevenue());
        assertEquals(new BigDecimal("300.00"), resp.getSubscriptionRevenue());
        assertEquals(new BigDecimal("2000.00"), resp.getTotalGrossRevenue());
        // 85% of 2000.00 = 1700.0000
        assertEquals(new BigDecimal("1700.0000"), resp.getNetProfit());

        // Ingest without period (defaults to current month)
        IngestRevenueEventRequest rDefault = IngestRevenueEventRequest.builder()
                .source("TRADING_FEE")
                .amount(new BigDecimal("50.00"))
                .build();
        RevenueMetricsResponse respDefault = analyticsService.ingestRevenue(rDefault);
        assertNotNull(respDefault);
        assertNotNull(respDefault.getPeriod());
    }

    @Test
    @DisplayName("Given IngestRevenueEventRequest with null currency, When ingested, Then default to USDT")
    void testIngestRevenue_NullCurrencyDefaultToUsdt() {
        IngestRevenueEventRequest req = new IngestRevenueEventRequest();
        req.setSource("OTHER_FEE");
        req.setAmount(new BigDecimal("250.00"));
        req.setPeriod("2026-12");
        req.setCurrency(null);

        RevenueMetricsResponse res = analyticsService.ingestRevenue(req);
        assertNotNull(res);
        assertEquals("USDT", res.getCurrency());
    }

    @Test
    @DisplayName("Given revenue in one currency, When another currency is ingested for the same period, Then reject it without changing the total")
    void rejectsMixedCurrenciesForTheSamePeriod() {
        // Given
        analyticsService.ingestRevenue(IngestRevenueEventRequest.builder()
                .source("TRADING_FEE").amount(new BigDecimal("100"))
                .period("2026-12").currency("USDT").build());

        // When
        IngestRevenueEventRequest differentCurrency = IngestRevenueEventRequest.builder()
                .source("LISTING_FEE").amount(new BigDecimal("20"))
                .period("2026-12").currency("EUR").build();
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> analyticsService.ingestRevenue(differentCurrency));

        // Then
        assertEquals("Revenue currency does not match the existing period", error.getMessage());
        RevenueMetricsResponse stored = analyticsService.getRevenueMetrics("2026-12");
        assertEquals("USDT", stored.getCurrency());
        assertEquals(new BigDecimal("100"), stored.getTotalGrossRevenue());
        assertEquals(BigDecimal.ZERO, stored.getListingFeeRevenue());
    }

    @Test
    @DisplayName("Given a currency with different casing and spaces, When revenue is ingested, Then aggregate it under the normalized currency")
    void normalizesCurrencyBeforeAggregation() {
        // Given
        analyticsService.ingestRevenue(IngestRevenueEventRequest.builder()
                .source("TRADING_FEE").amount(new BigDecimal("100"))
                .period("2026-12").currency(" usdt ").build());

        // When
        RevenueMetricsResponse result = analyticsService.ingestRevenue(IngestRevenueEventRequest.builder()
                .source("LISTING_FEE").amount(new BigDecimal("20"))
                .period("2026-12").currency("UsDt").build());

        // Then
        assertEquals("USDT", result.getCurrency());
        assertEquals(new BigDecimal("120"), result.getTotalGrossRevenue());
    }

    @Test
    @DisplayName("Given a blank currency, When revenue is ingested, Then use the default currency")
    void defaultsBlankCurrencyToUsdt() {
        // Given
        IngestRevenueEventRequest request = IngestRevenueEventRequest.builder()
                .source("TRADING_FEE").amount(new BigDecimal("10"))
                .period("2026-12").currency("  ").build();

        // When
        RevenueMetricsResponse result = analyticsService.ingestRevenue(request);

        // Then
        assertEquals("USDT", result.getCurrency());
    }

    @Test
    @DisplayName("Given missing trade fields, When a trade is ingested, Then reject each missing value")
    void rejectsMissingTradeFields() {
        // Given
        IngestTradeEventRequest missingSymbol = IngestTradeEventRequest.builder()
                .price(BigDecimal.ONE).quantity(BigDecimal.ONE).build();
        IngestTradeEventRequest missingPrice = IngestTradeEventRequest.builder()
                .symbol("BTC/USDT").quantity(BigDecimal.ONE).build();
        IngestTradeEventRequest missingQuantity = IngestTradeEventRequest.builder()
                .symbol("BTC/USDT").price(BigDecimal.ONE).build();

        // When
        IllegalArgumentException symbolError = assertThrows(IllegalArgumentException.class,
                () -> analyticsService.ingestTrade(missingSymbol));
        IllegalArgumentException priceError = assertThrows(IllegalArgumentException.class,
                () -> analyticsService.ingestTrade(missingPrice));
        IllegalArgumentException quantityError = assertThrows(IllegalArgumentException.class,
                () -> analyticsService.ingestTrade(missingQuantity));

        // Then
        assertEquals("Symbol cannot be blank", symbolError.getMessage());
        assertEquals("Price must be greater than zero", priceError.getMessage());
        assertEquals("Quantity must be greater than zero", quantityError.getMessage());
        assertEquals(0, volumeRepo.count());
    }

    @Test
    @DisplayName("Given missing revenue fields, When revenue is ingested, Then reject each missing value")
    void rejectsMissingRevenueFields() {
        // Given
        IngestRevenueEventRequest missingSource = IngestRevenueEventRequest.builder()
                .amount(BigDecimal.ONE).build();
        IngestRevenueEventRequest missingAmount = IngestRevenueEventRequest.builder()
                .source("TRADING_FEE").build();

        // When
        IllegalArgumentException sourceError = assertThrows(IllegalArgumentException.class,
                () -> analyticsService.ingestRevenue(missingSource));
        IllegalArgumentException amountError = assertThrows(IllegalArgumentException.class,
                () -> analyticsService.ingestRevenue(missingAmount));

        // Then
        assertEquals("Revenue source cannot be blank", sourceError.getMessage());
        assertEquals("Amount must be greater than zero", amountError.getMessage());
        assertEquals(0, revenueRepo.count());
    }

    @Test
    @DisplayName("Given a symbol without a recorded low and a trade without a fee, When ingested, Then initialize the low and leave fees unchanged")
    void initializesMissingLowAndIgnoresMissingFee() {
        // Given
        volumeRepo.save(TradingVolumeMetricEntity.builder()
                .symbol("BTC/USDT").highPrice24h(new BigDecimal("120")).build());
        IngestTradeEventRequest request = IngestTradeEventRequest.builder()
                .symbol("BTC/USDT").price(new BigDecimal("100"))
                .quantity(BigDecimal.ONE).fee(null).build();

        // When
        TradingVolumeMetricsResponse result = analyticsService.ingestTrade(request);

        // Then
        assertEquals(new BigDecimal("100"), result.getLowPrice24h());
        assertEquals(BigDecimal.ZERO, analyticsService.getPlatformMetrics().getTotalFeeRevenueUsdt());
    }

    @Test
    @DisplayName("Given a blank period, When revenue is ingested and queried, Then use the current period or latest record")
    void usesDefaultPeriodWhenBlank() {
        // Given
        IngestRevenueEventRequest request = IngestRevenueEventRequest.builder()
                .source("TRADING_FEE").amount(BigDecimal.ONE).period(" ").build();

        // When
        RevenueMetricsResponse ingested = analyticsService.ingestRevenue(request);
        RevenueMetricsResponse queried = analyticsService.getRevenueMetrics(" ");

        // Then
        assertNotNull(ingested.getPeriod());
        assertEquals(ingested.getPeriod(), queried.getPeriod());
        assertEquals(BigDecimal.ONE, queried.getTotalGrossRevenue());
    }

    @Test
    @DisplayName("Given a negative stored low, When a trade is ingested, Then skip the price change calculation")
    void skipsPriceChangeForInvalidStoredLow() {
        // Given
        volumeRepo.save(TradingVolumeMetricEntity.builder().symbol("BTC/USDT")
                .highPrice24h(new BigDecimal("120")).lowPrice24h(new BigDecimal("-1"))
                .priceChangePercent24h(new BigDecimal("7")).build());
        IngestTradeEventRequest request = IngestTradeEventRequest.builder().symbol("BTC/USDT")
                .price(new BigDecimal("100")).quantity(BigDecimal.ONE).build();

        // When
        TradingVolumeMetricsResponse result = analyticsService.ingestTrade(request);

        // Then
        assertEquals(new BigDecimal("7"), result.getPriceChangePercent24h());
    }

    @Test
    @DisplayName("Given a stored trade count of minus one, When a trade is ingested, Then skip the average calculation")
    void skipsAverageForNonpositiveStoredCount() {
        // Given
        platformRepo.save(PlatformDailyMetricEntity.builder().metricDate(LocalDate.now())
                .totalTradesCount(-1L).averageTradeSizeUsdt(new BigDecimal("7")).build());
        IngestTradeEventRequest request = IngestTradeEventRequest.builder().symbol("BTC/USDT")
                .price(new BigDecimal("100")).quantity(BigDecimal.ONE).build();

        // When
        analyticsService.ingestTrade(request);

        // Then
        assertEquals(new BigDecimal("7"), analyticsService.getPlatformMetrics().getAverageTradeSizeUsdt());
    }

    @Test
    @DisplayName("Given multiple symbols ingested, When getTradingVolumeMetrics called, Then return sorted by volume descending")
    void testGetTradingVolumeMetrics() {
        IngestTradeEventRequest tradeEth = IngestTradeEventRequest.builder()
                .symbol("ETH/USDT")
                .price(new BigDecimal("3500"))
                .quantity(new BigDecimal("10"))
                .build();

        IngestTradeEventRequest tradeBtc = IngestTradeEventRequest.builder()
                .symbol("BTC/USDT")
                .price(new BigDecimal("90000"))
                .quantity(new BigDecimal("50"))
                .build();

        analyticsService.ingestTrade(tradeEth);
        analyticsService.ingestTrade(tradeBtc);

        List<TradingVolumeMetricsResponse> list = analyticsService.getTradingVolumeMetrics();
        assertEquals(2, list.size());
        assertEquals("BTC/USDT", list.get(0).getSymbol());
        assertEquals("ETH/USDT", list.get(1).getSymbol());

        TradingVolumeMetricsResponse btc = analyticsService.getTradingVolumeBySymbol("BTC/USDT");
        assertEquals("BTC/USDT", btc.getSymbol());
    }

    @Test
    @DisplayName("Given non-existent symbol, When getTradingVolumeBySymbol called, Then throw IllegalArgumentException")
    void testGetTradingVolumeBySymbol_NotFound() {
        assertThrows(IllegalArgumentException.class, () -> analyticsService.getTradingVolumeBySymbol(null));
        assertThrows(IllegalArgumentException.class, () -> analyticsService.getTradingVolumeBySymbol("NON_EXISTENT"));
    }

    @Test
    @DisplayName("Given revenue queries for non-existent and existing periods, When queried, Then return expected metrics")
    void testGetRevenueMetrics() {
        RevenueMetricsResponse emptyPeriod = analyticsService.getRevenueMetrics("2025-01");
        assertNotNull(emptyPeriod);
        assertEquals("2025-01", emptyPeriod.getPeriod());
        assertEquals(BigDecimal.ZERO, emptyPeriod.getTotalGrossRevenue());

        RevenueMetricsResponse latest = analyticsService.getRevenueMetrics(null);
        assertNotNull(latest);
    }

    @Test
    @DisplayName("Given analytics state, When getAnalyticsOverview called, Then return aggregate summary")
    void testGetAnalyticsOverview() {
        IngestTradeEventRequest trade = IngestTradeEventRequest.builder()
                .symbol("SOL/USDT")
                .price(new BigDecimal("200"))
                .quantity(new BigDecimal("15"))
                .fee(new BigDecimal("3"))
                .build();
        analyticsService.ingestTrade(trade);

        AnalyticsOverviewResponse overview = analyticsService.getAnalyticsOverview();

        assertNotNull(overview);
        assertNotNull(overview.getPlatformSummary());
        assertNotNull(overview.getTopVolumeSymbols());
        assertEquals(1, overview.getTopVolumeSymbols().size());
        assertNotNull(overview.getRevenueSummary());
    }
}


