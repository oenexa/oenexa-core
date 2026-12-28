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
    @DisplayName("Given ExchangeIntegrationService, When initialized, Then 8 tier-1 exchange accounts including Bitget are available")
    void testExchangeAccountsInitialized() {
        List<ExchangeStatusDto> statuses = exchangeService.getAllExchangeStatuses();
        assertEquals(8, statuses.size());

        ExchangeStatusDto binance = exchangeService.getExchangeStatus(ExchangeId.BINANCE);
        assertNotNull(binance);
        assertEquals(ExchangeAccountStatus.ONLINE, binance.status());
        assertTrue(binance.websocketConnected());
        assertTrue(binance.supportedSymbols().contains("BTC-USDT"));

        ExchangeStatusDto bitget = exchangeService.getExchangeStatus(ExchangeId.BITGET);
        assertEquals(ExchangeId.BITGET, bitget.exchangeId());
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

    @Test
    @DisplayName("Given orders, balances, and credentials edge cases, When invoked via service, Then covers cancel, validation, masking, and market helpers")
    void testServiceEdgeCasesAndCancelLifecycle() {
        // Given: place and cancel an order persisted in DB
        ExchangeOrderRequestDto orderReq = new ExchangeOrderRequestDto(
                "CLI-CANCEL-001", "ETH-USDT", OrderSide.SELL, OrderType.MARKET, null, new BigDecimal("0.5"));
        ExchangeOrderResponseDto placed = exchangeService.placeOrder(ExchangeId.BINANCE, orderReq);
        ExchangeOrderResponseDto cancelled = exchangeService.cancelOrder(ExchangeId.BINANCE, placed.exchangeOrderId(), "ETH-USDT");
        assertEquals(ExchangeOrderStatus.CANCELLED, cancelled.status());
        assertEquals(ExchangeOrderStatus.CANCELLED, orderRepository.findByClientOrderId("CLI-CANCEL-001").orElseThrow().getStatus());

        // Market & balance delegates
        assertNotNull(exchangeService.getTicker(ExchangeId.BITGET, "BTC-USDT"));
        assertNotNull(exchangeService.getOrderBook(ExchangeId.BITGET, "BTC-USDT", 5));
        assertTrue(exchangeService.getPrice(ExchangeId.BITGET, "BTC-USDT").signum() > 0);
        assertFalse(exchangeService.getBalances(ExchangeId.BITGET).isEmpty());
        assertEquals(5, exchangeService.getTradeHistory(ExchangeId.BITGET, "BTC-USDT", 5).size());

        // Register credentials with passphrase and short key (< 8 chars -> **** masking), plus list all (null filter)
        ExchangeCredentialsResponse bitgetCreds = exchangeService.registerCredentials(new RegisterExchangeCredentialsRequest(
                ExchangeId.BITGET, "Bitget-Demo", "short", "secret-val", "pass-val", true));
        assertEquals("****", bitgetCreds.maskedApiKey());
        assertFalse(exchangeService.getCredentials(null).isEmpty());
        assertFalse(exchangeService.getCredentials(ExchangeId.BITGET).isEmpty());

        // Validate missing credentials -> throws
        assertThrows(IllegalArgumentException.class, () -> exchangeService.validateAndActivate("missing-cred-id"));

        // Invalid credentials entity (blank secret) -> INVALID_CREDENTIALS + decrypt fallback path
        ExchangeCredentialsEntity badCreds = new ExchangeCredentialsEntity();
        badCreds.setExchangeId(ExchangeId.BINANCE);
        badCreds.setAccountLabel("Corrupt-Cred");
        badCreds.setApiKeyEncrypted("v1:not-valid-base64!!!");
        badCreds.setApiSecretEncrypted(" ");
        badCreds.setIsTestnet(true);
        ExchangeCredentialsEntity savedBad = credentialsRepository.save(badCreds);

        ExchangeCredentialsResponse invalidResp = exchangeService.validateAndActivate(savedBad.getId());
        assertEquals(ExchangeCredentialsStatus.INVALID_CREDENTIALS, invalidResp.status());
        assertFalse(invalidResp.tradingEnabled());

        // Missing exchange account status -> throws
        accountRepository.deleteAll();
        assertThrows(IllegalArgumentException.class, () -> exchangeService.getExchangeStatus(ExchangeId.BINANCE));

        // Register with null apiKey/apiSecret/isTestnet fails DB NOT NULL constraint on flush
        assertThrows(RuntimeException.class, () -> {
            exchangeService.registerCredentials(
                    new RegisterExchangeCredentialsRequest(ExchangeId.BINANCE, "NullKeys", null, null, null, null));
            credentialsRepository.flush();
        });
    }
}
