package org.oenexa.exchange.intelligence;

import org.oenexa.exchange.connector.ExchangeConnector;
import org.oenexa.exchange.connector.ExchangeConnectorRegistry;
import org.oenexa.exchange.dto.ExchangeOrderBookDto;
import org.oenexa.exchange.dto.ExchangeTickerDto;
import org.oenexa.exchange.dto.PriceLevelDto;
import org.oenexa.exchange.entity.ExchangeId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Phase 4 AI Trading Assistant Engine.
 * Evaluates live exchange ticker and order-book microstructure to produce
 * risk-profiled trade recommendations, position sizing, and stop-loss/take-profit levels.
 */
@Service
public class AiTradingAssistantService {

    @Value("${oenexa.ai.assistant.bullish-imbalance-threshold:0.10}")
    private BigDecimal bullishImbalanceThreshold = new BigDecimal("0.10");

    @Value("${oenexa.ai.assistant.bearish-imbalance-threshold:-0.10}")
    private BigDecimal bearishImbalanceThreshold = new BigDecimal("-0.10");

    @Value("${oenexa.ai.assistant.high-volatility-threshold-percent:6.00}")
    private BigDecimal highVolatilityThresholdPercent = new BigDecimal("6.00");

    @Value("${oenexa.ai.assistant.risk-fraction.conservative:0.05}")
    private BigDecimal conservativeRiskFraction = new BigDecimal("0.05");

    @Value("${oenexa.ai.assistant.risk-fraction.balanced:0.15}")
    private BigDecimal balancedRiskFraction = new BigDecimal("0.15");

    @Value("${oenexa.ai.assistant.risk-fraction.aggressive:0.30}")
    private BigDecimal aggressiveRiskFraction = new BigDecimal("0.30");

    private final ExchangeConnectorRegistry connectorRegistry;

    public AiTradingAssistantService(ExchangeConnectorRegistry connectorRegistry) {
        this.connectorRegistry = connectorRegistry;
    }

    public enum RiskProfile {
        CONSERVATIVE, BALANCED, AGGRESSIVE
    }

    public record AssistantAnalysisRequest(
            String symbol,
            ExchangeId exchangeId,
            BigDecimal portfolioUsdt,
            RiskProfile riskProfile
    ) {}

    public record TradeRecommendationDto(
            String symbol,
            ExchangeId exchangeId,
            String action,
            BigDecimal confidenceScore,
            BigDecimal currentPrice,
            BigDecimal spreadBps,
            BigDecimal volatility24hPercent,
            BigDecimal orderBookImbalance,
            BigDecimal recommendedAllocationUsdt,
            BigDecimal recommendedQuantity,
            BigDecimal suggestedStopLoss,
            BigDecimal suggestedTakeProfit,
            List<String> rationale,
            Instant generatedAt
    ) {}

    public TradeRecommendationDto analyzeMarket(AssistantAnalysisRequest request) {
        if (request == null || request.symbol() == null || request.symbol().isBlank()) {
            throw new IllegalArgumentException("symbol is required for AI market analysis");
        }
        if (request.portfolioUsdt() == null || request.portfolioUsdt().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("portfolioUsdt must be strictly positive");
        }

        ExchangeId exchangeId = request.exchangeId() != null ? request.exchangeId() : ExchangeId.BINANCE;
        RiskProfile profile = request.riskProfile() != null ? request.riskProfile() : RiskProfile.BALANCED;
        String symbol = request.symbol().trim().toUpperCase();

        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        ExchangeTickerDto ticker = connector.getTicker(symbol);
        ExchangeOrderBookDto orderBook = connector.getOrderBook(symbol, 10);

        BigDecimal price = ticker.price();
        BigDecimal spreadBps = BigDecimal.ZERO;
        if (price.compareTo(BigDecimal.ZERO) > 0 && ticker.ask() != null && ticker.bid() != null) {
            spreadBps = ticker.ask().subtract(ticker.bid())
                    .divide(price, 6, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("10000"))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal volatilityPct = BigDecimal.ZERO;
        if (ticker.low24h() != null && ticker.high24h() != null && ticker.low24h().compareTo(BigDecimal.ZERO) > 0) {
            volatilityPct = ticker.high24h().subtract(ticker.low24h())
                    .divide(ticker.low24h(), 6, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal bidVol = orderBook.bids().stream()
                .map(PriceLevelDto::quantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal askVol = orderBook.asks().stream()
                .map(PriceLevelDto::quantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalDepth = bidVol.add(askVol);
        BigDecimal imbalance = totalDepth.compareTo(BigDecimal.ZERO) > 0
                ? bidVol.subtract(askVol).divide(totalDepth, 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<String> rationale = new ArrayList<>();
        BigDecimal change24h = ticker.change24hPercent() != null ? ticker.change24hPercent() : BigDecimal.ZERO;

        String action = "HOLD";
        BigDecimal confidence = new BigDecimal("55.00");

        if (imbalance.compareTo(bullishImbalanceThreshold) >= 0 || change24h.compareTo(new BigDecimal("1.50")) >= 0) {
            action = "BUY";
            confidence = new BigDecimal("72.50");
            rationale.add("Positive order-book/momentum bias detected (24h change=" + change24h + "%, imbalance=" + imbalance + ")");
        } else if (imbalance.compareTo(bearishImbalanceThreshold) <= 0 || change24h.compareTo(new BigDecimal("-1.50")) <= 0) {
            action = "SELL";
            confidence = new BigDecimal("72.50");
            rationale.add("Bearish order-book/momentum bias detected (24h change=" + change24h + "%, imbalance=" + imbalance + ")");
        } else {
            rationale.add("Balanced microstructure with neutral momentum; holding or range-grid strategy preferred");
        }

        BigDecimal riskFraction = switch (profile) {
            case CONSERVATIVE -> conservativeRiskFraction;
            case BALANCED -> balancedRiskFraction;
            case AGGRESSIVE -> aggressiveRiskFraction;
        };

        if (volatilityPct.compareTo(highVolatilityThresholdPercent) > 0) {
            riskFraction = riskFraction.multiply(new BigDecimal("0.60"));
            rationale.add("Elevated 24h volatility (" + volatilityPct + "%) — position sizing scaled down by 40%");
        } else {
            rationale.add("24h volatility (" + volatilityPct + "%) within normal regime");
        }

        BigDecimal allocation = request.portfolioUsdt().multiply(riskFraction).setScale(2, RoundingMode.HALF_UP);
        BigDecimal quantity = price.compareTo(BigDecimal.ZERO) > 0
                ? allocation.divide(price, 6, RoundingMode.DOWN)
                : BigDecimal.ZERO;

        BigDecimal stopLossPct = switch (profile) {
            case CONSERVATIVE -> new BigDecimal("0.02");
            case BALANCED -> new BigDecimal("0.04");
            case AGGRESSIVE -> new BigDecimal("0.07");
        };
        BigDecimal takeProfitPct = stopLossPct.multiply(new BigDecimal("2.0"));

        BigDecimal stopLoss = "SELL".equals(action)
                ? price.multiply(BigDecimal.ONE.add(stopLossPct)).setScale(4, RoundingMode.HALF_UP)
                : price.multiply(BigDecimal.ONE.subtract(stopLossPct)).setScale(4, RoundingMode.HALF_UP);
        BigDecimal takeProfit = "SELL".equals(action)
                ? price.multiply(BigDecimal.ONE.subtract(takeProfitPct)).setScale(4, RoundingMode.HALF_UP)
                : price.multiply(BigDecimal.ONE.add(takeProfitPct)).setScale(4, RoundingMode.HALF_UP);

        return new TradeRecommendationDto(
                symbol,
                exchangeId,
                action,
                confidence,
                price,
                spreadBps,
                volatilityPct,
                imbalance,
                allocation,
                quantity,
                stopLoss,
                takeProfit,
                rationale,
                Instant.now()
        );
    }
}
