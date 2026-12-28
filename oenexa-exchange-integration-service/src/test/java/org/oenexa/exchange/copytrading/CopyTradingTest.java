package org.oenexa.exchange.copytrading;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.common.model.OrderSide;
import org.oenexa.exchange.connector.ExchangeConnectorRegistry;
import org.oenexa.exchange.connector.venue.BinanceConnector;
import org.oenexa.exchange.copytrading.controller.CopyTradingController;
import org.oenexa.exchange.copytrading.dto.CopySubscription;
import org.oenexa.exchange.copytrading.dto.LeadTradeSignalRequest;
import org.oenexa.exchange.copytrading.dto.LeadTraderProfile;
import org.oenexa.exchange.copytrading.dto.RegisterLeadTraderRequest;
import org.oenexa.exchange.copytrading.dto.ReplicatedOrderResult;
import org.oenexa.exchange.copytrading.dto.SubscribeFollowerRequest;
import org.oenexa.exchange.copytrading.service.CopyTradingService;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CopyTrading: Lead Trader Registry, Follower Subscriptions & Signal Replication")
class CopyTradingTest {

    private CopyTradingService copyTradingService;
    private CopyTradingController copyTradingController;

    @BeforeEach
    void setUp() {
        ExchangeConnectorRegistry registry = new ExchangeConnectorRegistry(List.of(new BinanceConnector()));
        copyTradingService = new CopyTradingService(registry);
        copyTradingController = new CopyTradingController(copyTradingService);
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
    @DisplayName("Given edge cases in CopyTradingService, When exercised, Then enforces all validation, default, and skip rules")
    void givenCopyTradingEdgeCases_whenExercised_thenCoversAllBranches() {
        // Given / When / Then: validation errors on registerLeadTrader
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
        copyTradingService.subscribe(
                new SubscribeFollowerRequest("follower-B", "lead-default", new BigDecimal("100.00"), new BigDecimal("0.000001"), new BigDecimal("100.00")));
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

        // Replicate with null exchangeId and null price; sub1 inactive (skipped), sub2 rounds to 0 qty (skipped)
        List<ReplicatedOrderResult> skippedResults = copyTradingService.replicateLeadTrade(
                new LeadTradeSignalRequest("lead-default", null, "BTC-USDT", OrderSide.SELL, new BigDecimal("0.000001"), null));
        assertTrue(skippedResults.isEmpty());
    }
}
