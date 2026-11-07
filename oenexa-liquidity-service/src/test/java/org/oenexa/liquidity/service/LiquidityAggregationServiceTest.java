package org.oenexa.liquidity.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.liquidity.dto.*;
import org.oenexa.liquidity.kafka.FakeLiquidityEventPublisher;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LiquidityAggregationServiceTest {

    private LiquidityAggregationServiceImpl liquidityService;
    private FakeLiquidityEventPublisher fakeEventPublisher;

    @BeforeEach
    void setUp() {
        LiquidityVenueRegistry registry = new LiquidityVenueRegistry();
        fakeEventPublisher = new FakeLiquidityEventPublisher();
        liquidityService = new LiquidityAggregationServiceImpl(registry, fakeEventPublisher);
    }

    @Test
    @DisplayName("Given LiquidityVenueRegistry, When all venues queried, Then return 7 connected venues with fee tiers")
    void testGetVenues() {
        List<LiquidityVenueDto> venues = liquidityService.getVenues();
        assertEquals(7, venues.size());

        LiquidityVenueDto binance = liquidityService.getVenue("BINANCE");
        assertNotNull(binance);
        assertEquals("BINANCE", binance.exchangeId());
        assertEquals("ONLINE", binance.status());
        assertEquals(0, binance.takerFeeRate().compareTo(new BigDecimal("0.000750")));
    }

    @Test
    @DisplayName("Given symbol and depth, When consolidated orderbook requested, Then return merged depth with venue tags")
    void testGetConsolidatedDepth() {
        ConsolidatedOrderBookDto cob = liquidityService.getConsolidatedDepth("BTC-USDT", 20);
        assertNotNull(cob);
        assertEquals("BTC-USDT", cob.symbol());
        assertEquals(20, cob.bids().size());
        assertEquals(20, cob.asks().size());

        assertTrue(cob.bestAsk().compareTo(cob.bestBid()) >= 0);
        assertNotNull(cob.bids().get(0).venue());
    }

    @Test
    @DisplayName("Given order for 3.0 BTC, When SOR route estimated, Then order is sliced across multiple venues optimizing VWAP")
    void testEstimateRouteMultiVenueSlice() {
        RouteEstimateRequest request = new RouteEstimateRequest(
            "BTC-USDT",
            "BUY",
            new BigDecimal("3.0")
        );

        RouteEstimateResponse route = liquidityService.estimateRoute(request);
        assertNotNull(route);
        assertEquals("BTC-USDT", route.symbol());
        assertEquals("BUY", route.side());
        assertEquals(0, route.requestedQuantity().compareTo(new BigDecimal("3.0")));
        assertTrue(route.slices().size() >= 2, "Order for 3 BTC should be sliced across at least 2 venues");

        BigDecimal totalAllocated = route.slices().stream()
            .map(OrderSliceDto::allocatedQuantity)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, totalAllocated.compareTo(new BigDecimal("3.0")));

        assertNotNull(route.estimatedVwap());
        assertTrue(route.estimatedVwap().compareTo(new BigDecimal("68000.00")) > 0);
        assertTrue(route.totalEstimatedFees().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(route.priceImprovementUsd().compareTo(BigDecimal.ZERO) > 0);

        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
            .anyMatch(e -> e.contains("liquidity.order.routed:" + route.routeId())));
    }

    @Test
    @DisplayName("Given execution request, When route executed, Then return completed execution with child orders")
    void testExecuteRoute() {
        ExecuteRouteRequest request = new ExecuteRouteRequest(
            null,
            "CLI-SOR-ORD-001",
            "ETH-USDT",
            "BUY",
            new BigDecimal("5.0")
        );

        LiquidityExecutionResult result = liquidityService.executeRoute(request);
        assertNotNull(result);
        assertEquals("CLI-SOR-ORD-001", result.clientOrderId());
        assertEquals("COMPLETED", result.status());
        assertEquals(0, result.totalExecutedQty().compareTo(new BigDecimal("5.0")));
        assertNotNull(result.actualVwap());
        assertTrue(result.childOrders().size() >= 2);

        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
            .anyMatch(e -> e.contains("liquidity.order.executed:CLI-SOR-ORD-001")));
    }
}
