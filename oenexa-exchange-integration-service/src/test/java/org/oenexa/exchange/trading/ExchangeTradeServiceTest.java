package org.oenexa.exchange.trading;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.common.model.OrderSide;
import org.oenexa.exchange.common.model.OrderType;
import org.oenexa.exchange.messaging.kafka.FakeExchangeEventPublisher;
import org.oenexa.exchange.trading.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.trading.entity.ExchangeOrderEntity;
import org.oenexa.exchange.trading.entity.ExchangeOrderStatus;
import org.oenexa.exchange.trading.repository.ExchangeOrderRepository;
import org.oenexa.exchange.trading.service.ExchangeTradeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("ExchangeTradeService: Order Execution, Cancellation, Balances & Event Publishing")
class ExchangeTradeServiceTest {

    @Autowired
    private ExchangeTradeService tradeService;

    @Autowired
    private ExchangeOrderRepository orderRepository;

    @Autowired
    private FakeExchangeEventPublisher fakeEventPublisher;

    @BeforeEach
    void setUp() {
        fakeEventPublisher.clear();
    }

    @Test
    @DisplayName("Given order execution request, When placed through ExchangeTradeService, Then persists order and emits Kafka events")
    void givenOrderRequest_whenPlaced_thenPersistsAndEmitsEvents() {
        // Given
        ExchangeOrderRequestDto request = new ExchangeOrderRequestDto(
                "CLI-TEST-001",
                "BTC-USDT",
                OrderSide.BUY,
                OrderType.LIMIT,
                new BigDecimal("68450.00"),
                new BigDecimal("1.0")
        );

        // When
        ExchangeOrderResponseDto response = tradeService.placeOrder(ExchangeId.BINANCE, request);

        // Then
        assertNotNull(response);
        assertEquals(ExchangeOrderStatus.FILLED, response.status());

        ExchangeOrderEntity savedOrder = orderRepository.findByClientOrderId("CLI-TEST-001")
                .orElseThrow(() -> new AssertionError("Order should be persisted"));
        assertEquals(ExchangeOrderStatus.FILLED, savedOrder.getStatus());
        assertEquals(ExchangeId.BINANCE, savedOrder.getExchangeId());

        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
                .anyMatch(e -> e.contains("exchange.order.placed:CLI-TEST-001")));
        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
                .anyMatch(e -> e.contains("exchange.order.filled:CLI-TEST-001")));
    }

    @Test
    @DisplayName("Given persisted order and exchange venue, When cancelled and balances queried, Then updates DB status and returns balances")
    void givenPersistedOrder_whenCancelledAndBalancesQueried_thenUpdatesStatusAndReturnsBalances() {
        // Given
        ExchangeOrderRequestDto orderReq = new ExchangeOrderRequestDto(
                "CLI-CANCEL-001", "ETH-USDT", OrderSide.SELL, OrderType.MARKET, null, new BigDecimal("0.5"));
        ExchangeOrderResponseDto placed = tradeService.placeOrder(ExchangeId.BINANCE, orderReq);

        // When
        ExchangeOrderResponseDto cancelled = tradeService.cancelOrder(ExchangeId.BINANCE, placed.exchangeOrderId(), "ETH-USDT");

        // Then
        assertEquals(ExchangeOrderStatus.CANCELLED, cancelled.status());
        assertEquals(ExchangeOrderStatus.CANCELLED, orderRepository.findByClientOrderId("CLI-CANCEL-001").orElseThrow().getStatus());
        assertFalse(tradeService.getBalances(ExchangeId.BITGET).isEmpty());
    }
}
