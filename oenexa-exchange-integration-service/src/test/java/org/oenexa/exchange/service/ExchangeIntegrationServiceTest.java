package org.oenexa.exchange.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.connector.*;
import org.oenexa.exchange.dto.*;
import org.oenexa.exchange.entity.*;
import org.oenexa.exchange.kafka.FakeExchangeEventPublisher;
import org.oenexa.exchange.repository.ExchangeAccountRepository;
import org.oenexa.exchange.repository.ExchangeCredentialsRepository;
import org.oenexa.exchange.repository.ExchangeOrderRepository;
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
class ExchangeIntegrationServiceTest {

    @Autowired
    private ExchangeIntegrationService exchangeService;

    @Autowired
    private ExchangeAccountRepository accountRepository;

    @Autowired
    private ExchangeCredentialsRepository credentialsRepository;

    @Autowired
    private ExchangeOrderRepository orderRepository;

    @Autowired
    private FakeExchangeEventPublisher fakeEventPublisher;

    @BeforeEach
    void setUp() {
        fakeEventPublisher.clear();
    }

    @Test
    @DisplayName("Given ExchangeIntegrationService, When initialized, Then 7 tier-1 exchange accounts are available")
    void testExchangeAccountsInitialized() {
        List<ExchangeStatusDto> statuses = exchangeService.getAllExchangeStatuses();
        assertEquals(7, statuses.size());

        ExchangeStatusDto binance = exchangeService.getExchangeStatus(ExchangeId.BINANCE);
        assertNotNull(binance);
        assertEquals(ExchangeAccountStatus.ONLINE, binance.status());
        assertTrue(binance.websocketConnected());
        assertTrue(binance.supportedSymbols().contains("BTC-USDT"));
    }

    @Test
    @DisplayName("Given valid credentials request, When registered, Then save with masked key and publish event")
    void testRegisterCredentials() {
        RegisterExchangeCredentialsRequest req = new RegisterExchangeCredentialsRequest(
            ExchangeId.BINANCE,
            "Primary-Binance-MM",
            "api-key-1234567890abcdef",
            "api-secret-fedcba0987654321",
            null,
            false
        );

        ExchangeCredentialsResponse resp = exchangeService.registerCredentials(req);
        assertNotNull(resp);
        assertEquals(ExchangeId.BINANCE, resp.exchangeId());
        assertEquals("Primary-Binance-MM", resp.accountLabel());
        assertTrue(resp.maskedApiKey().startsWith("api-"));
        assertTrue(resp.maskedApiKey().endsWith("cdef"));
        assertEquals(ExchangeCredentialsStatus.ACTIVE, resp.status());

        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
            .anyMatch(e -> e.contains("exchange.connected:BINANCE:Primary-Binance-MM")));
    }

    @Test
    @DisplayName("Given order execution request, When placed through service, Then save order in database and emit Kafka events")
    void testPlaceOrderLifecycle() {
        ExchangeOrderRequestDto request = new ExchangeOrderRequestDto(
            "CLI-TEST-001",
            "BTC-USDT",
            OrderSide.BUY,
            OrderType.LIMIT,
            new BigDecimal("68450.00"),
            new BigDecimal("1.0")
        );

        ExchangeOrderResponseDto response = exchangeService.placeOrder(ExchangeId.BINANCE, request);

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
    @DisplayName("Given blank encryption key, When registering credentials, Then fail closed with IllegalStateException")
    void testRegisterCredentialsFailsClosedWithoutEncryptionKey() {
        // Given
        ExchangeIntegrationServiceImpl unconfigured = new ExchangeIntegrationServiceImpl(
                new ExchangeConnectorRegistry(List.of()),
                credentialsRepository,
                accountRepository,
                orderRepository,
                fakeEventPublisher
        );
        RegisterExchangeCredentialsRequest req = new RegisterExchangeCredentialsRequest(
                ExchangeId.BINANCE,
                "Missing-Key-Account",
                "api-key-1234567890",
                "api-secret-1234567890",
                null,
                true
        );

        // When / Then
        assertThrows(IllegalStateException.class, () -> unconfigured.registerCredentials(req));
    }
}
