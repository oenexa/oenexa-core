package org.oenexa.oms.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.oms.dto.*;
import org.oenexa.oms.entity.*;
import org.oenexa.oms.kafka.FakeOmsEventPublisher;
import org.oenexa.oms.repository.OmsChildOrderRepository;
import org.oenexa.oms.repository.OmsExecutionRepository;
import org.oenexa.oms.repository.OmsOrderRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OmsOrderServiceTest {

    @Autowired
    private OmsOrderService omsService;

    @Autowired
    private OmsOrderRepository orderRepository;

    @Autowired
    private OmsChildOrderRepository childOrderRepository;

    @Autowired
    private OmsExecutionRepository executionRepository;

    @Autowired
    private FakeOmsEventPublisher fakeEventPublisher;

    @BeforeEach
    void setUp() {
        fakeEventPublisher.clear();
    }

    @Test
    @DisplayName("Given valid Market Buy Order for 2.5 BTC, When created, Then lock USDT balance, slice across venues and fill")
    void testCreateMarketBuyOrder() {
        CreateOrderRequest request = new CreateOrderRequest(
            "CLI-BUY-BTC-001",
            "user-100001",
            "BTC-USDT",
            OrderSide.BUY,
            OrderType.MARKET,
            null,
            null,
            new BigDecimal("2.5"),
            null
        );

        OrderResponseDto response = omsService.createOrder(request);

        assertNotNull(response);
        assertEquals("CLI-BUY-BTC-001", response.clientOrderId());
        assertEquals("user-100001", response.userId());
        assertEquals("BTC-USDT", response.symbol());
        assertEquals(OrderSide.BUY, response.side());
        assertEquals(OmsOrderStatus.FILLED, response.status());
        assertEquals(0, response.executedQuantity().compareTo(new BigDecimal("2.5")));
        assertEquals(0, response.remainingQuantity().compareTo(BigDecimal.ZERO));
        assertEquals("USDT", response.lockedCurrency());
        assertTrue(response.lockedAmount().compareTo(new BigDecimal("100000.00")) > 0, "Locked amount should be > 100,000 USDT for 2.5 BTC");
        assertNotNull(response.executedVwap());
        assertTrue(response.totalFees().compareTo(BigDecimal.ZERO) > 0);

        // Verify child orders
        List<ChildOrderSummaryDto> children = response.childOrders();
        assertTrue(children.size() >= 2, "Order should be sliced across at least 2 venues");

        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
            .anyMatch(e -> e.contains("order.created:CLI-BUY-BTC-001")));
        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
            .anyMatch(e -> e.contains("order.filled:CLI-BUY-BTC-001")));
    }

    @Test
    @DisplayName("Given Limit Sell Order for 10 ETH, When created, Then lock ETH base balance and slice across venues")
    void testCreateLimitSellOrder() {
        CreateOrderRequest request = new CreateOrderRequest(
            "CLI-SELL-ETH-001",
            "user-100002",
            "ETH-USDT",
            OrderSide.SELL,
            OrderType.LIMIT,
            new BigDecimal("3550.00"),
            null,
            new BigDecimal("10.0"),
            null
        );

        OrderResponseDto response = omsService.createOrder(request);

        assertNotNull(response);
        assertEquals("CLI-SELL-ETH-001", response.clientOrderId());
        assertEquals(OrderSide.SELL, response.side());
        assertEquals("ETH", response.lockedCurrency());
        assertEquals(0, response.lockedAmount().compareTo(new BigDecimal("10.0")));
        assertEquals(OmsOrderStatus.FILLED, response.status());
    }

    @Test
    @DisplayName("Given open order, When cancelOrder is invoked, Then cancel and emit cancellation event")
    void testCancelOrder() {
        OmsOrderEntity order = new OmsOrderEntity();
        order.setClientOrderId("CLI-CANCEL-TEST");
        order.setUserId("user-100003");
        order.setSymbol("SOL-USDT");
        order.setSide(OrderSide.BUY);
        order.setOrderType(OrderType.STOP_LOSS);
        order.setStatus(OmsOrderStatus.OPEN);
        order.setPrice(new BigDecimal("185.00"));
        order.setQuantity(new BigDecimal("5.0"));
        order.setRemainingQuantity(new BigDecimal("5.0"));
        order.setLockedAmount(new BigDecimal("925.00"));
        order.setLockedCurrency("USDT");
        order = orderRepository.save(order);

        CancelOrderResponse cancelResp = omsService.cancelOrder(order.getId(), "user-100003");
        assertNotNull(cancelResp);
        assertEquals(OmsOrderStatus.CANCELLED, cancelResp.status());

        OmsOrderEntity updated = orderRepository.findById(order.getId()).orElseThrow();
        assertEquals(OmsOrderStatus.CANCELLED, updated.getStatus());

        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
            .anyMatch(e -> e.contains("order.cancelled:CLI-CANCEL-TEST")));
    }
}
