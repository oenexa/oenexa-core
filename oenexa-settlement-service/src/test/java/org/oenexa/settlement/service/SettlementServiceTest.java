package org.oenexa.settlement.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.settlement.dto.ExchangeObligationDto;
import org.oenexa.settlement.dto.SettleTradeRequest;
import org.oenexa.settlement.dto.SettlementResponseDto;
import org.oenexa.settlement.entity.ObligationStatus;
import org.oenexa.settlement.entity.SettlementStatus;
import org.oenexa.settlement.kafka.FakeSettlementEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class SettlementServiceTest {

    @Autowired
    private SettlementService settlementService;

    @Autowired
    private FakeSettlementEventPublisher eventPublisher;

    @BeforeEach
    void setUp() {
        eventPublisher.clear();
    }

    @Test
    @DisplayName("Should successfully settle internal trade with double-entry fee calculation")
    void shouldSettleInternalTradeSuccessfully() {
        String tradeId = "trade-" + UUID.randomUUID();
        String orderId = "order-" + UUID.randomUUID();
        String buyerId = "user-buyer-1001";
        String sellerId = "user-seller-1002";

        // Buy 2.5 BTC @ 60,000 USDT = 150,000 USDT
        SettleTradeRequest request = new SettleTradeRequest(
            tradeId,
            orderId,
            buyerId,
            sellerId,
            "BTC-USDT",
            new BigDecimal("60000.00"),
            new BigDecimal("2.50000000"),
            new BigDecimal("0.0010"), // 0.1% buyer fee = 150 USDT
            new BigDecimal("0.0010"), // 0.1% seller fee = 150 USDT
            false,
            null
        );

        SettlementResponseDto result = settlementService.settleTrade(request);

        assertNotNull(result);
        assertEquals(tradeId, result.tradeId());
        assertEquals(orderId, result.orderId());
        assertEquals("BTC", result.baseCurrency());
        assertEquals("USDT", result.quoteCurrency());
        assertEquals(new BigDecimal("150000.00000000"), result.quoteAmount());
        assertEquals(new BigDecimal("150.00000000"), result.buyerFee());
        assertEquals(new BigDecimal("150.00000000"), result.sellerFee());
        assertEquals(new BigDecimal("300.00000000"), result.totalPlatformRevenue());
        assertEquals(SettlementStatus.SETTLED, result.status());

        // Verify events
        List<String> events = eventPublisher.getPublishedEvents();
        assertTrue(events.stream().anyMatch(e -> e.startsWith("settlement.started:" + tradeId)));
        assertTrue(events.stream().anyMatch(e -> e.startsWith("settlement.completed:" + tradeId)));

        // Verify query by tradeId
        SettlementResponseDto queried = settlementService.getSettlementByTradeId(tradeId);
        assertEquals(tradeId, queried.tradeId());
        assertEquals(buyerId, queried.buyerUserId());

        // Verify query by user
        List<SettlementResponseDto> buyerSettlements = settlementService.getSettlementsByUser(buyerId);
        assertFalse(buyerSettlements.isEmpty());
        assertTrue(buyerSettlements.stream().anyMatch(s -> s.tradeId().equals(tradeId)));
    }

    @Test
    @DisplayName("Should track exchange settlement obligations for external routed fills")
    void shouldTrackExternalExchangeObligations() {
        String exchange = "binance";
        String tradeId1 = "ext-trade-" + UUID.randomUUID();
        String tradeId2 = "ext-trade-" + UUID.randomUUID();

        // 1 BTC @ 65,000 USDT routed to Binance
        settlementService.settleTrade(new SettleTradeRequest(
            tradeId1,
            "order-ext-1",
            "buyer-99",
            "seller-external",
            "BTC-USDT",
            new BigDecimal("65000.00"),
            new BigDecimal("1.00000000"),
            new BigDecimal("0.0008"),
            new BigDecimal("0.0008"),
            true,
            exchange
        ));

        // 0.5 BTC @ 65,000 USDT routed to Binance
        settlementService.settleTrade(new SettleTradeRequest(
            tradeId2,
            "order-ext-2",
            "buyer-99",
            "seller-external",
            "BTC-USDT",
            new BigDecimal("65000.00"),
            new BigDecimal("0.50000000"),
            new BigDecimal("0.0008"),
            new BigDecimal("0.0008"),
            true,
            exchange
        ));

        List<ExchangeObligationDto> obligations = settlementService.getExchangeObligations();
        assertFalse(obligations.isEmpty());

        ExchangeObligationDto binanceOb = obligations.stream()
            .filter(o -> o.exchangeId().equals(exchange) && o.currency().equals("USDT"))
            .findFirst()
            .orElseThrow();

        // 65,000 + 32,500 = 97,500
        assertEquals(new BigDecimal("97500.00000000"), binanceOb.netObligationAmount());
        assertEquals(ObligationStatus.OPEN, binanceOb.status());

        // Partial reconciliation
        ExchangeObligationDto partial = settlementService.reconcileExchangeObligation(exchange, "USDT", new BigDecimal("50000.00000000"));
        assertEquals(new BigDecimal("47500.00000000"), partial.netObligationAmount());
        assertEquals(ObligationStatus.RECONCILED, partial.status());

        // Full clear
        ExchangeObligationDto cleared = settlementService.reconcileExchangeObligation(exchange, "USDT", new BigDecimal("47500.00000000"));
        assertEquals(new BigDecimal("0.00000000"), cleared.netObligationAmount());
        assertEquals(ObligationStatus.CLEARED, cleared.status());
    }

    @Test
    @DisplayName("Should enforce idempotency when the same tradeId is submitted multiple times")
    void shouldEnforceIdempotencyOnDuplicateTradeSubmission() {
        String duplicateTradeId = "dup-trade-" + UUID.randomUUID();
        SettleTradeRequest request = new SettleTradeRequest(
            duplicateTradeId,
            "order-dup-1",
            "buyer-dup",
            "seller-dup",
            "ETH-USDT",
            new BigDecimal("3500.00"),
            new BigDecimal("2.00000000"),
            new BigDecimal("0.0010"),
            new BigDecimal("0.0010"),
            false,
            null
        );

        // First execution
        SettlementResponseDto firstResult = settlementService.settleTrade(request);
        assertNotNull(firstResult);
        assertEquals(duplicateTradeId, firstResult.tradeId());

        // Second execution with identical tradeId
        SettlementResponseDto secondResult = settlementService.settleTrade(request);
        assertNotNull(secondResult);
        assertEquals(firstResult.settlementId(), secondResult.settlementId());
        assertEquals(firstResult.tradeId(), secondResult.tradeId());
        assertEquals(firstResult.quoteAmount(), secondResult.quoteAmount());
    }
}
