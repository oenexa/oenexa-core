package org.oenexa.exchange.assistant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.assistant.controller.AiTradingAssistantController;
import org.oenexa.exchange.assistant.dto.AssistantAnalysisRequest;
import org.oenexa.exchange.assistant.dto.RiskProfile;
import org.oenexa.exchange.assistant.dto.TradeRecommendationDto;
import org.oenexa.exchange.assistant.service.AiTradingAssistantService;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.AbstractExchangeConnector;
import org.oenexa.exchange.connector.ExchangeConnectorRegistry;
import org.oenexa.exchange.connector.venue.BinanceConnector;
import org.oenexa.exchange.market.dto.ExchangeOrderBookDto;
import org.oenexa.exchange.market.dto.ExchangeTickerDto;
import org.oenexa.exchange.market.dto.PriceLevelDto;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AiTradingAssistant: Microstructure Signals, Volatility Scaling & Risk-Profiled Sizing")
class AiTradingAssistantTest {

    private AiTradingAssistantController aiAssistantController;

    @BeforeEach
    void setUp() {
        ExchangeConnectorRegistry registry = new ExchangeConnectorRegistry(List.of(new BinanceConnector()));
        AiTradingAssistantService aiAssistantService = new AiTradingAssistantService(registry);
        aiAssistantController = new AiTradingAssistantController(aiAssistantService);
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
    @DisplayName("Given bearish, neutral, and empty-depth market regimes, When AI assistant analyzes, Then outputs SELL, HOLD, and volatility-adjusted recommendations")
    void givenMultipleMarketRegimes_whenAiAssistantAnalyzes_thenCoversAllDecisionBranches() {
        // Given: fake connector with controllable ticker & order book (zero Mockito)
        class StubMarketConnector extends AbstractExchangeConnector {
            private final ExchangeTickerDto ticker;
            private final ExchangeOrderBookDto book;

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

        // When / Then 1: Bearish + high volatility (>6%) + BALANCED profile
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

        // When / Then 2: Neutral + low volatility + empty order book + null defaults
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

        // When / Then 3: Zero-price ticker guard branch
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
