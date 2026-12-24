package org.oenexa.exchange.intelligence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.connector.AbstractExchangeConnector;
import org.oenexa.exchange.connector.BinanceConnector;
import org.oenexa.exchange.connector.ExchangeConnectorRegistry;
import org.oenexa.exchange.dto.ExchangeOrderBookDto;
import org.oenexa.exchange.dto.ExchangeTickerDto;
import org.oenexa.exchange.dto.PriceLevelDto;
import org.oenexa.exchange.entity.ExchangeId;
import org.oenexa.exchange.entity.OrderSide;
import org.oenexa.exchange.intelligence.AiTradingAssistantService.AssistantAnalysisRequest;
import org.oenexa.exchange.intelligence.AiTradingAssistantService.RiskProfile;
import org.oenexa.exchange.intelligence.AiTradingAssistantService.TradeRecommendationDto;
import org.oenexa.exchange.intelligence.CopyTradingService.*;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CopyTradingAndAiAssistantTest {

    private CopyTradingService copyTradingService;
    private CopyTradingController copyTradingController;
    private AiTradingAssistantService aiAssistantService;
    private AiTradingAssistantController aiAssistantController;

    @BeforeEach
    void setUp() {
        ExchangeConnectorRegistry registry = new ExchangeConnectorRegistry(List.of(new BinanceConnector()));
        copyTradingService = new CopyTradingService(registry);
        copyTradingController = new CopyTradingController(copyTradingService);
        aiAssistantService = new AiTradingAssistantService(registry);
        aiAssistantController = new AiTradingAssistantController(aiAssistantService);
    }

    @Test
    @DisplayName("Given registered lead trader and subscribed follower, When lead trade signal is replicated, Then follower receives proportionally capped order")
    void givenLeadTraderAndFollower_whenSignalReplicated_thenExecutesCappedCopyOrder() {
        // Given
        var leaderResp = copyTradingController.registerLeader(new RegisterLeadTraderRequest(
                "lead-alpha", "Alpha Quant", "BTC Momentum", new BigDecimal("15.00")
        ));
        assertEquals(HttpStatus.CREATED, leaderResp.getStatusCode());

        var subResp = copyTradingController.subscribe(new SubscribeFollowerRequest(
                "follower-42", "lead-alpha", new BigDecimal("5000.00"), new BigDecimal("0.50"), new BigDecimal("2000.00")
        ));
        assertEquals(HttpStatus.CREATED, subResp.getStatusCode());
        CopySubscription sub = (CopySubscription) subResp.getBody().get("data");
        assertTrue(sub.active());
        assertEquals(1, copyTradingService.listLeadTraders().get(0).followerCount());

        // When
        var repResp = copyTradingController.replicateTrade(new LeadTradeSignalRequest(
                "lead-alpha", ExchangeId.BINANCE, "BTC-USDT", OrderSide.BUY, new BigDecimal("0.10"), new BigDecimal("50000.00")
        ));

        // Then: desired = 0.05 BTC ($2,500), capped by maxOrderUsdt ($2,000 / $50,000 = 0.04 BTC)
        assertEquals(HttpStatus.OK, repResp.getStatusCode());
        @SuppressWarnings("unchecked")
        List<ReplicatedOrderResult> results = (List<ReplicatedOrderResult>) repResp.getBody().get("data");
        assertEquals(1, results.size());
        assertEquals(0, new BigDecimal("0.040000").compareTo(results.get(0).executedQuantity()));
        assertEquals("FILLED", results.get(0).status());

        // When: unsubscribe
        var unsubResp = copyTradingController.unsubscribe(sub.subscriptionId());
        assertEquals(HttpStatus.OK, unsubResp.getStatusCode());
        assertFalse(((CopySubscription) unsubResp.getBody().get("data")).active());
        assertEquals(0, copyTradingService.listLeadTraders().get(0).followerCount());
    }

    @Test
    @DisplayName("Given invalid copy trading parameters, When controller endpoints called, Then returns 400 or 404")
    void givenInvalidCopyTradingInputs_whenCalled_thenReturnsValidationErrors() {
        // Given / When / Then
        assertEquals(HttpStatus.BAD_REQUEST, copyTradingController.registerLeader(
                new RegisterLeadTraderRequest("lead-bad", "Bad", "Strat", new BigDecimal("95.00"))
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, copyTradingController.subscribe(
                new SubscribeFollowerRequest("f1", "missing-lead", new BigDecimal("1000"), BigDecimal.ONE, BigDecimal.TEN)
        ).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, copyTradingController.unsubscribe("cp_missing").getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, copyTradingController.replicateTrade(
                new LeadTradeSignalRequest("missing", ExchangeId.BINANCE, "BTC-USDT", OrderSide.BUY, BigDecimal.ONE, BigDecimal.TEN)
        ).getStatusCode());
        assertEquals(HttpStatus.OK, copyTradingController.listLeaders().getStatusCode());
        assertEquals(HttpStatus.OK, copyTradingController.listSubscriptions(null).getStatusCode());
    }

    @Test
    @DisplayName("Given live exchange market data and risk profile, When AI assistant analyzes market, Then returns structured recommendation with stop-loss and take-profit")
    void givenMarketAndRiskProfiles_whenAiAssistantAnalyzes_thenReturnsRiskAdjustedRecommendation() {
        // Given
        AssistantAnalysisRequest conservativeReq = new AssistantAnalysisRequest(
                "BTC-USDT", ExchangeId.BINANCE, new BigDecimal("10000.00"), RiskProfile.CONSERVATIVE
        );
        AssistantAnalysisRequest aggressiveReq = new AssistantAnalysisRequest(
                "BTC-USDT", ExchangeId.BINANCE, new BigDecimal("10000.00"), RiskProfile.AGGRESSIVE
        );

        // When
        var consResp = aiAssistantController.analyze(conservativeReq);
        var aggrResp = aiAssistantController.analyze(aggressiveReq);

        // Then
        assertEquals(HttpStatus.OK, consResp.getStatusCode());
        TradeRecommendationDto cons = (TradeRecommendationDto) consResp.getBody().get("data");
        TradeRecommendationDto aggr = (TradeRecommendationDto) aggrResp.getBody().get("data");

        assertNotNull(cons.action());
        assertTrue(cons.currentPrice().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(cons.recommendedAllocationUsdt().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(aggr.recommendedAllocationUsdt().compareTo(cons.recommendedAllocationUsdt()) > 0);
        assertFalse(cons.rationale().isEmpty());
    }

    @Test
    @DisplayName("Given invalid AI analysis request, When analyze endpoint called, Then returns 400 Bad Request")
    void givenInvalidAiRequest_whenAnalyzeCalled_thenReturnsBadRequest() {
        // Given / When / Then
        assertEquals(HttpStatus.BAD_REQUEST, aiAssistantController.analyze(
                new AssistantAnalysisRequest("", ExchangeId.BINANCE, new BigDecimal("1000"), RiskProfile.BALANCED)
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, aiAssistantController.analyze(
                new AssistantAnalysisRequest("BTC-USDT", ExchangeId.BINANCE, BigDecimal.ZERO, RiskProfile.BALANCED)
        ).getStatusCode());
    }

    @Test
    @DisplayName("Given edge cases in CopyTradingService, When exercised, Then enforces all validation, default, and skip rules")
    void givenCopyTradingEdgeCases_whenExercised_thenCoversAllBranches() {
        // Validation errors on registerLeadTrader
        assertThrows(IllegalArgumentException.class, () -> copyTradingService.registerLeadTrader(null));
        assertThrows(IllegalArgumentException.class, () -> copyTradingService.registerLeadTrader(
                new RegisterLeadTraderRequest("", "Name", null, null)));

        // Default strategy + null profitShare
        LeadTraderProfile defaultLead = copyTradingService.registerLeadTrader(
                new RegisterLeadTraderRequest("lead-default", "Default Leader", null, null));
        assertEquals("Spot Momentum", defaultLead.strategyName());
        assertEquals(0, BigDecimal.ZERO.compareTo(defaultLead.profitSharePercent()));

        // Subscribe validation errors
        assertThrows(IllegalArgumentException.class, () -> copyTradingService.subscribe(null));
        assertThrows(IllegalArgumentException.class, () -> copyTradingService.subscribe(
                new SubscribeFollowerRequest("f1", "lead-default", new BigDecimal("10.00"), BigDecimal.ONE, null)));
        assertThrows(IllegalArgumentException.class, () -> copyTradingService.subscribe(
                new SubscribeFollowerRequest("f1", "lead-default", new BigDecimal("1000.00"), new BigDecimal("9.00"), null)));

        // Subscribe with null copyRatio and null maxOrderUsdt (uses defaults)
        CopySubscription sub1 = copyTradingService.subscribe(
                new SubscribeFollowerRequest("follower-A", "lead-default", new BigDecimal("1000.00"), null, null));
        CopySubscription sub2 = copyTradingService.subscribe(
                new SubscribeFollowerRequest("follower-B", "lead-default", new BigDecimal("100.00"), new BigDecimal("0.000001"), new BigDecimal("100.00")));
        // Another lead trader + follower to exercise lead-ID filter branch on replication
        copyTradingService.registerLeadTrader(new RegisterLeadTraderRequest("lead-other", "Other", "Strat", BigDecimal.TEN));
        copyTradingService.subscribe(new SubscribeFollowerRequest("follower-C", "lead-other", new BigDecimal("500.00"), BigDecimal.ONE, null));

        // Filter subscriptions by followerUserId
        assertEquals(1, copyTradingService.listSubscriptions("follower-A").size());

        // Double unsubscribe returns inactive subscription idempotently
        copyTradingService.unsubscribe(sub1.subscriptionId());
        assertFalse(copyTradingService.unsubscribe(sub1.subscriptionId()).active());

        // Replicate validation errors
        assertThrows(IllegalArgumentException.class, () -> copyTradingService.replicateLeadTrade(null));
        assertThrows(IllegalArgumentException.class, () -> copyTradingService.replicateLeadTrade(
                new LeadTradeSignalRequest("lead-default", null, "BTC-USDT", OrderSide.BUY, BigDecimal.ZERO, null)));

        // Replicate with null exchangeId and null price (resolves live/fallback price); sub1 inactive (skipped), sub2 rounds to 0 qty (skipped)
        List<ReplicatedOrderResult> skippedResults = copyTradingService.replicateLeadTrade(
                new LeadTradeSignalRequest("lead-default", null, "BTC-USDT", OrderSide.SELL, new BigDecimal("0.000001"), null));
        assertTrue(skippedResults.isEmpty());
    }

    @Test
    @DisplayName("Given bearish, neutral, and empty-depth market regimes, When AI assistant analyzes, Then outputs SELL, HOLD, and volatility-adjusted recommendations")
    void givenMultipleMarketRegimes_whenAiAssistantAnalyzes_thenCoversAllDecisionBranches() {
        // Fake connector with controllable ticker & order book (zero Mockito)
        class StubMarketConnector extends AbstractExchangeConnector {
            private ExchangeTickerDto ticker;
            private ExchangeOrderBookDto book;

            StubMarketConnector(ExchangeTickerDto ticker, ExchangeOrderBookDto book) {
                super(ExchangeId.BINANCE, "StubBinance", BigDecimal.ZERO, 5);
                this.ticker = ticker;
                this.book = book;
            }

            @Override
            public ExchangeTickerDto getTicker(String symbol) {
                return ticker;
            }

            @Override
            public ExchangeOrderBookDto getOrderBook(String symbol, int depth) {
                return book;
            }
        }

        // 1. Bearish + high volatility (>6%) + BALANCED profile
        ExchangeTickerDto bearishTicker = new ExchangeTickerDto(
                ExchangeId.BINANCE, "ETH-USDT", new BigDecimal("3000.00"),
                new BigDecimal("2999.00"), new BigDecimal("3001.00"),
                new BigDecimal("3300.00"), new BigDecimal("2900.00"),
                new BigDecimal("50000"), new BigDecimal("-3.50"), Instant.now()
        );
        ExchangeOrderBookDto bearishBook = new ExchangeOrderBookDto(
                ExchangeId.BINANCE, "ETH-USDT",
                List.of(new PriceLevelDto(new BigDecimal("2999"), new BigDecimal("2.0"))),
                List.of(new PriceLevelDto(new BigDecimal("3001"), new BigDecimal("10.0"))),
                Instant.now()
        );
        AiTradingAssistantService bearishAi = new AiTradingAssistantService(
                new ExchangeConnectorRegistry(List.of(new StubMarketConnector(bearishTicker, bearishBook)))
        );
        TradeRecommendationDto sellRec = bearishAi.analyzeMarket(new AssistantAnalysisRequest(
                "ETH-USDT", ExchangeId.BINANCE, new BigDecimal("10000.00"), RiskProfile.BALANCED));
        assertEquals("SELL", sellRec.action());
        assertTrue(sellRec.suggestedStopLoss().compareTo(sellRec.currentPrice()) > 0);
        assertTrue(sellRec.suggestedTakeProfit().compareTo(sellRec.currentPrice()) < 0);

        // 2. Neutral + low volatility + empty order book + null exchangeId/riskProfile defaults
        ExchangeTickerDto neutralTicker = new ExchangeTickerDto(
                ExchangeId.BINANCE, "USDC-USDT", new BigDecimal("1.0000"),
                new BigDecimal("0.9999"), new BigDecimal("1.0001"),
                new BigDecimal("1.0100"), new BigDecimal("0.9900"),
                new BigDecimal("100000"), null, Instant.now()
        );
        ExchangeOrderBookDto emptyBook = new ExchangeOrderBookDto(
                ExchangeId.BINANCE, "USDC-USDT", List.of(), List.of(), Instant.now()
        );
        AiTradingAssistantService neutralAi = new AiTradingAssistantService(
                new ExchangeConnectorRegistry(List.of(new StubMarketConnector(neutralTicker, emptyBook)))
        );
        TradeRecommendationDto holdRec = neutralAi.analyzeMarket(new AssistantAnalysisRequest(
                "USDC-USDT", null, new BigDecimal("10000.00"), null));
        assertEquals("HOLD", holdRec.action());
        assertEquals(0, BigDecimal.ZERO.compareTo(holdRec.orderBookImbalance()));

        // 3. Zero-price ticker guard branch
        ExchangeTickerDto zeroPriceTicker = new ExchangeTickerDto(
                ExchangeId.BINANCE, "ZERO-USDT", BigDecimal.ZERO,
                null, null, null, null, BigDecimal.ZERO, BigDecimal.ZERO, Instant.now()
        );
        AiTradingAssistantService zeroAi = new AiTradingAssistantService(
                new ExchangeConnectorRegistry(List.of(new StubMarketConnector(zeroPriceTicker, emptyBook)))
        );
        TradeRecommendationDto zeroRec = zeroAi.analyzeMarket(new AssistantAnalysisRequest(
                "ZERO-USDT", ExchangeId.BINANCE, new BigDecimal("1000.00"), RiskProfile.CONSERVATIVE));
        assertEquals(0, BigDecimal.ZERO.compareTo(zeroRec.recommendedQuantity()));
    }
}
