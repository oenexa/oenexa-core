package org.oenexa.exchange.credentials;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.ExchangeConnectorRegistry;
import org.oenexa.exchange.credentials.dto.ExchangeCredentialsResponse;
import org.oenexa.exchange.credentials.dto.RegisterExchangeCredentialsRequest;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsStatus;
import org.oenexa.exchange.credentials.repository.ExchangeCredentialsRepository;
import org.oenexa.exchange.credentials.service.ExchangeCredentialsService;
import org.oenexa.exchange.messaging.kafka.FakeExchangeEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("ExchangeCredentialsService: AES-256-GCM Encryption, Validation & Masking")
class ExchangeCredentialsServiceTest {

    @Autowired
    private ExchangeCredentialsService credentialsService;

    @Autowired
    private ExchangeCredentialsRepository credentialsRepository;

    @Autowired
    private FakeExchangeEventPublisher fakeEventPublisher;

    @BeforeEach
    void setUp() {
        fakeEventPublisher.clear();
    }

    @Test
    @DisplayName("Given valid credentials request, When registered, Then encrypts, masks key, and publishes connected event")
    void givenValidCredentials_whenRegistered_thenEncryptsMasksAndPublishesEvent() {
        // Given
        RegisterExchangeCredentialsRequest req = new RegisterExchangeCredentialsRequest(
                ExchangeId.BINANCE,
                "Primary-Binance-MM",
                "api-key-1234567890abcdef",
                "api-secret-fedcba0987654321",
                null,
                false
        );

        // When
        ExchangeCredentialsResponse resp = credentialsService.registerCredentials(req);

        // Then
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
    @DisplayName("Given blank encryption key, When registering credentials, Then fails closed with IllegalStateException")
    void givenBlankEncryptionKey_whenRegistering_thenFailsClosed() {
        // Given
        ExchangeCredentialsService unconfigured = new ExchangeCredentialsService(
                new ExchangeConnectorRegistry(List.of()),
                credentialsRepository,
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
    @DisplayName("Given short keys, corrupt ciphertext, missing IDs, and null DB columns, When exercised, Then handles all credential edge cases safely")
    void givenCredentialEdgeCases_whenExercised_thenHandlesMaskingValidationAndConstraints() {
        // Given / When: register credentials with passphrase and short key (<8 chars -> **** masking)
        ExchangeCredentialsResponse bitgetCreds = credentialsService.registerCredentials(new RegisterExchangeCredentialsRequest(
                ExchangeId.BITGET, "Bitget-Demo", "short", "secret-val", "pass-val", true));

        // Then
        assertEquals("****", bitgetCreds.maskedApiKey());
        assertFalse(credentialsService.getCredentials(null).isEmpty());
        assertFalse(credentialsService.getCredentials(ExchangeId.BITGET).isEmpty());

        // Missing credentials -> throws
        assertThrows(IllegalArgumentException.class, () -> credentialsService.validateAndActivate("missing-cred-id"));

        // Invalid credentials entity (blank secret) -> INVALID_CREDENTIALS + decrypt fallback path
        ExchangeCredentialsEntity badCreds = new ExchangeCredentialsEntity();
        badCreds.setExchangeId(ExchangeId.BINANCE);
        badCreds.setAccountLabel("Corrupt-Cred");
        badCreds.setApiKeyEncrypted("v1:not-valid-base64!!!");
        badCreds.setApiSecretEncrypted(" ");
        badCreds.setIsTestnet(true);
        ExchangeCredentialsEntity savedBad = credentialsRepository.save(badCreds);

        ExchangeCredentialsResponse invalidResp = credentialsService.validateAndActivate(savedBad.getId());
        assertEquals(ExchangeCredentialsStatus.INVALID_CREDENTIALS, invalidResp.status());
        assertFalse(invalidResp.tradingEnabled());

        // Null apiKey/apiSecret/isTestnet fails DB NOT NULL constraint on flush
        assertThrows(RuntimeException.class, () -> {
            credentialsService.registerCredentials(
                    new RegisterExchangeCredentialsRequest(ExchangeId.BINANCE, "NullKeys", null, null, null, null));
            credentialsRepository.flush();
        });
    }
}
