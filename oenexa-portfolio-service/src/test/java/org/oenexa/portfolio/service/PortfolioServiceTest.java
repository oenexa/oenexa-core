package org.oenexa.portfolio.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.portfolio.dto.*;
import org.oenexa.portfolio.kafka.FakePortfolioEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class PortfolioServiceTest {

    @Autowired
    private PortfolioService portfolioService;

    @Autowired
    private FakePortfolioEventPublisher eventPublisher;

    @BeforeEach
    void setUp() {
        eventPublisher.clear();
    }

    @Test
    @DisplayName("Should track BUY lots and calculate weighted average cost basis")
    void shouldTrackBuyLotsAndAverageCostBasis() {
        String userId = "user-port-" + UUID.randomUUID();

        // 1. Buy 1.0 BTC @ $60,000
        PositionDto pos1 = portfolioService.recordTrade(new RecordTradeLotRequest(
            userId,
            "BTC",
            "BUY",
            new BigDecimal("1.00000000"),
            new BigDecimal("60000.00")
        ));

        assertEquals(new BigDecimal("1.00000000"), pos1.totalQuantity());
        assertEquals(new BigDecimal("60000.00000000"), pos1.averageEntryPriceUsd());
        assertEquals(new BigDecimal("60000.00000000"), pos1.totalCostBasisUsd());
        assertEquals(new BigDecimal("68500.00000000"), pos1.currentValuationUsd()); // 1.0 * $68,500
        assertEquals(new BigDecimal("8500.00000000"), pos1.unrealizedPnlUsd());

        // 2. Buy another 1.0 BTC @ $70,000
        PositionDto pos2 = portfolioService.recordTrade(new RecordTradeLotRequest(
            userId,
            "BTC",
            "BUY",
            new BigDecimal("1.00000000"),
            new BigDecimal("70000.00")
        ));

        assertEquals(new BigDecimal("2.00000000"), pos2.totalQuantity());
        assertEquals(new BigDecimal("130000.00000000"), pos2.totalCostBasisUsd());
        assertEquals(new BigDecimal("65000.00000000"), pos2.averageEntryPriceUsd()); // (60k + 70k) / 2
        assertEquals(new BigDecimal("137000.00000000"), pos2.currentValuationUsd()); // 2.0 * $68,500
        assertEquals(new BigDecimal("7000.00000000"), pos2.unrealizedPnlUsd());
    }

    @Test
    @DisplayName("Should deplete lots via strict FIFO and accurately compute Realized PnL on SELL")
    void shouldDepleteLotsFifoAndComputeRealizedPnl() {
        String userId = "user-fifo-" + UUID.randomUUID();

        // Lot 1: 1.0 BTC @ $60,000
        portfolioService.recordTrade(new RecordTradeLotRequest(
            userId, "BTC", "BUY", new BigDecimal("1.00000000"), new BigDecimal("60000.00")
        ));

        // Lot 2: 1.0 BTC @ $70,000
        portfolioService.recordTrade(new RecordTradeLotRequest(
            userId, "BTC", "BUY", new BigDecimal("1.00000000"), new BigDecimal("70000.00")
        ));

        // Sell 1.5 BTC @ $72,000
        // Expected FIFO depletion:
        // - 1.0 BTC from Lot 1 @ $60,000: gain = 1.0 * ($72,000 - $60,000) = $12,000
        // - 0.5 BTC from Lot 2 @ $70,000: gain = 0.5 * ($72,000 - $70,000) = $1,000
        // Total Realized PnL = $13,000
        PositionDto sellPos = portfolioService.recordTrade(new RecordTradeLotRequest(
            userId, "BTC", "SELL", new BigDecimal("1.50000000"), new BigDecimal("72000.00")
        ));

        assertEquals(new BigDecimal("0.50000000"), sellPos.totalQuantity());
        assertEquals(new BigDecimal("13000.00000000"), sellPos.realizedPnlUsd());
        // Remaining lot is 0.5 BTC @ $70,000
        assertEquals(new BigDecimal("35000.00000000"), sellPos.totalCostBasisUsd());
        assertEquals(new BigDecimal("70000.00000000"), sellPos.averageEntryPriceUsd());

        // Verify summary
        PortfolioSummaryDto summary = portfolioService.getPortfolioSummary(userId);
        assertNotNull(summary);
        assertEquals(new BigDecimal("13000.00"), summary.totalRealizedPnlUsd());
        assertEquals(new BigDecimal("34250.00"), summary.totalPortfolioValueUsd()); // 0.5 * $68,500
    }

    @Test
    @DisplayName("Should calculate multi-asset portfolio allocations and performance")
    void shouldCalculateMultiAssetPortfolioAllocations() {
        String userId = "user-multi-" + UUID.randomUUID();

        // 1 BTC @ 60,000 (Mkt: 68,500)
        portfolioService.recordTrade(new RecordTradeLotRequest(
            userId, "BTC", "BUY", new BigDecimal("1.0"), new BigDecimal("60000.00")
        ));

        // 10 ETH @ 3,000 (Mkt: 3,550 -> 35,500)
        portfolioService.recordTrade(new RecordTradeLotRequest(
            userId, "ETH", "BUY", new BigDecimal("10.0"), new BigDecimal("3000.00")
        ));

        PortfolioSummaryDto summary = portfolioService.getPortfolioSummary(userId);
        assertEquals(2, summary.allocations().size());

        // Total Valuation = 68,500 + 35,500 = 104,000
        assertEquals(new BigDecimal("104000.00"), summary.totalPortfolioValueUsd());
        assertEquals(new BigDecimal("90000.00"), summary.totalCostBasisUsd());
        assertEquals(new BigDecimal("14000.00"), summary.totalUnrealizedPnlUsd());

        PortfolioPerformanceDto perf = portfolioService.getPortfolioPerformance(userId);
        assertNotNull(perf);
        assertEquals(new BigDecimal("14000.00"), perf.totalProfitLossUsd());
        assertEquals(new BigDecimal("100.00"), perf.winRatePercent());
    }
}
