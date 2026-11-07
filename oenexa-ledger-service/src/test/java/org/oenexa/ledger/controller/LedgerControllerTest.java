package org.oenexa.ledger.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.ledger.dto.*;
import org.oenexa.ledger.repository.LedgerAccountRepository;
import org.oenexa.ledger.repository.LedgerEntryRepository;
import org.oenexa.ledger.repository.LedgerJournalRepository;
import org.oenexa.ledger.service.LedgerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("LedgerController HTTP Integration Test Suite")
class LedgerControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired
    private LedgerAccountRepository accountRepository;

    @Autowired
    private LedgerJournalRepository journalRepository;

    @Autowired
    private LedgerEntryRepository entryRepository;

    @Autowired
    private LedgerService ledgerService;

    private static final Long TEST_USER_ID = 100001L;

    @BeforeEach
    void setUp() {
        entryRepository.deleteAll();
        journalRepository.deleteAll();
        accountRepository.deleteAll();
        ledgerService.initDefaultAccountsIfEmpty();
    }

    @Test
    @DisplayName("Should post deposit credit via POST /api/v1/ledger/credit")
    void testDepositCreditEndpoint() throws Exception {
        LedgerCreditRequest req = LedgerCreditRequest.builder()
                .userId(TEST_USER_ID)
                .currency("USDT")
                .amount(new BigDecimal("250.000000000000000000"))
                .referenceId("DEP-HTTP-001")
                .referenceType("CRYPTO_DEPOSIT")
                .description("Test deposit credit via HTTP")
                .build();

        HttpRequest httpReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/ledger/credit"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(req)))
                .build();

        HttpResponse<String> resp = httpClient.send(httpReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<LedgerJournalResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );
        assertTrue(apiResp.isSuccess());
        assertEquals("DEPOSIT", apiResp.getData().transactionType());
        assertEquals(new BigDecimal("250.000000000000000000"), apiResp.getData().totalDebit());
    }

    @Test
    @DisplayName("Should retrieve 5-balance summary via GET /api/v1/ledger/balances/{userId}")
    void testGetUserBalancesEndpoint() throws Exception {
        // Pre-credit 500 USDT
        testDepositCreditEndpoint();

        HttpRequest httpReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/ledger/balances/" + TEST_USER_ID + "?currency=USDT"))
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(httpReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<User5BalanceSummaryDto> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );
        assertTrue(apiResp.isSuccess());
        assertEquals(new BigDecimal("250.000000000000000000"), apiResp.getData().available());
        assertEquals(new BigDecimal("250.000000000000000000"), apiResp.getData().total());
    }

    @Test
    @DisplayName("Should lock and unlock balances via POST /api/v1/ledger/lock and /unlock")
    void testLockAndUnlockEndpoints() throws Exception {
        // Pre-credit 1000 USDT
        testDepositCreditEndpoint();

        // Lock 100 USDT
        LedgerLockRequest lockReq = LedgerLockRequest.builder()
                .userId(TEST_USER_ID)
                .currency("USDT")
                .amount(new BigDecimal("100.000000000000000000"))
                .reason("Limit Buy Order")
                .build();

        HttpRequest lockHttpReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/ledger/lock"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(lockReq)))
                .build();

        HttpResponse<String> lockResp = httpClient.send(lockHttpReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, lockResp.statusCode());

        // Unlock 50 USDT
        LedgerLockRequest unlockReq = LedgerLockRequest.builder()
                .userId(TEST_USER_ID)
                .currency("USDT")
                .amount(new BigDecimal("50.000000000000000000"))
                .reason("Cancel Order Partial")
                .build();

        HttpRequest unlockHttpReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/ledger/unlock"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(unlockReq)))
                .build();

        HttpResponse<String> unlockResp = httpClient.send(unlockHttpReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, unlockResp.statusCode());
    }

    @Test
    @DisplayName("Should retrieve ledger journals via GET /api/v1/ledger/journals")
    void testGetJournalsEndpoint() throws Exception {
        testDepositCreditEndpoint();

        HttpRequest httpReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/ledger/journals?currency=USDT"))
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(httpReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<List<LedgerJournalResponse>> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );
        assertTrue(apiResp.isSuccess());
        assertFalse(apiResp.getData().isEmpty());
    }
}
