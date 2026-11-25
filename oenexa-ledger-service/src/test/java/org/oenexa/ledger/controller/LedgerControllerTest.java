package org.oenexa.ledger.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.ledger.dto.*;
import org.oenexa.ledger.repository.LedgerAccountRepository;
import org.oenexa.ledger.repository.LedgerEntryRepository;
import org.oenexa.ledger.repository.LedgerJournalRepository;
import org.oenexa.ledger.service.LedgerService;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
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
@DisplayName("LedgerController HTTP Integration & Security Test Suite")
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

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private static final Long TEST_USER_ID = 100001L;
    private static final Long OTHER_USER_ID = 100002L;

    @BeforeEach
    void setUp() {
        entryRepository.deleteAll();
        journalRepository.deleteAll();
        accountRepository.deleteAll();
        ledgerService.initDefaultAccountsIfEmpty();
    }

    @Test
    @DisplayName("Given authenticated credit/debit/transfer workflow, When HTTP endpoints invoked, Then persist journals and return 200")
    void testCreditDebitTransferAndBalanceEndpoints() throws Exception {
        // Given
        String token = issueUserJwt();
        LedgerCreditRequest creditReq = LedgerCreditRequest.builder()
                .userId(TEST_USER_ID)
                .currency("USDT")
                .amount(new BigDecimal("250.000000000000000000"))
                .referenceId("DEP-HTTP-001")
                .referenceType("CRYPTO_DEPOSIT")
                .description("Test deposit credit via HTTP")
                .build();

        // When: POST /credit
        HttpResponse<String> creditResp = postJson("/api/v1/ledger/credit", creditReq, token);
        assertEquals(200, creditResp.statusCode());
        ApiResponse<LedgerJournalResponse> creditBody = objectMapper.readValue(creditResp.body(), new TypeReference<>() {});
        assertTrue(creditBody.isSuccess());
        assertEquals("DEPOSIT", creditBody.getData().transactionType());

        // When: POST /debit
        LedgerDebitRequest debitReq = LedgerDebitRequest.builder()
                .userId(TEST_USER_ID)
                .currency("USDT")
                .amount(new BigDecimal("50.000000000000000000"))
                .referenceId("WTH-HTTP-001")
                .build();
        HttpResponse<String> debitResp = postJson("/api/v1/ledger/debit", debitReq, token);
        assertEquals(200, debitResp.statusCode());

        // When: POST /transfer
        LedgerTransferRequest transferReq = LedgerTransferRequest.builder()
                .fromUserId(TEST_USER_ID)
                .toUserId(OTHER_USER_ID)
                .currency("USDT")
                .amount(new BigDecimal("40.000000000000000000"))
                .feeAmount(new BigDecimal("1.000000000000000000"))
                .referenceId("TRD-HTTP-001")
                .build();
        HttpResponse<String> transferResp = postJson("/api/v1/ledger/transfer", transferReq, token);
        assertEquals(200, transferResp.statusCode());

        // Then: GET /balances/{userId} with and without currency query param
        HttpResponse<String> singleBal = get("/api/v1/ledger/balances/" + TEST_USER_ID + "?currency=USDT", token);
        assertEquals(200, singleBal.statusCode());
        ApiResponse<User5BalanceSummaryDto> balBody = objectMapper.readValue(singleBal.body(), new TypeReference<>() {});
        assertEquals(new BigDecimal("159.000000000000000000"), balBody.getData().available());

        HttpResponse<String> allBals = get("/api/v1/ledger/balances/" + TEST_USER_ID + "?currency=%20%20", token);
        assertEquals(200, allBals.statusCode());

        HttpResponse<String> allBalsNoParam = get("/api/v1/ledger/balances/" + TEST_USER_ID, token);
        assertEquals(200, allBalsNoParam.statusCode());
        ApiResponse<List<User5BalanceSummaryDto>> allList = objectMapper.readValue(allBalsNoParam.body(), new TypeReference<>() {});
        assertEquals(1, allList.getData().size());
    }

    @Test
    @DisplayName("Given funded account, When lock, unlock, and journal queries execute, Then cover lock/unlock and filters")
    void testLockUnlockAndJournalEndpoints() throws Exception {
        // Given
        String token = issueUserJwt();
        postJson("/api/v1/ledger/credit", LedgerCreditRequest.builder()
                .userId(TEST_USER_ID).currency("USDT").amount(new BigDecimal("250.000000000000000000")).build(), token);

        // When
        HttpResponse<String> lockResp = postJson("/api/v1/ledger/lock", LedgerLockRequest.builder()
                .userId(TEST_USER_ID).currency("USDT").amount(new BigDecimal("100.000000000000000000"))
                .reason("Limit Buy").build(), token);
        HttpResponse<String> unlockResp = postJson("/api/v1/ledger/unlock", LedgerLockRequest.builder()
                .userId(TEST_USER_ID).currency("USDT").amount(new BigDecimal("50.000000000000000000"))
                .reason("Partial Cancel").build(), token);

        HttpResponse<String> byCurrency = get("/api/v1/ledger/journals?currency=USDT", token);
        HttpResponse<String> allJournals = get("/api/v1/ledger/journals", token);

        // Then
        assertEquals(200, lockResp.statusCode());
        assertEquals(200, unlockResp.statusCode());
        assertEquals(200, byCurrency.statusCode());
        assertEquals(200, allJournals.statusCode());
        ApiResponse<List<LedgerJournalResponse>> parsed = objectMapper.readValue(byCurrency.body(), new TypeReference<>() {});
        assertEquals(3, parsed.getData().size());
    }

    @Test
    @DisplayName("Given invalid payloads or unauthenticated requests, When calling ledger API, Then return 400, 401, or 422")
    void testErrorResponsesAndSecurityEnforcement() throws Exception {
        // Given
        String token = issueUserJwt();

        // Unauthenticated
        HttpResponse<String> unauth = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create("http://localhost:" + port + "/api/v1/ledger/journals")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, unauth.statusCode());

        // Validation error (blank currency) -> 400
        HttpResponse<String> invalidBody = postJson("/api/v1/ledger/credit",
                LedgerCreditRequest.builder().userId(TEST_USER_ID).currency(" ").amount(new BigDecimal("10.0")).build(), token);
        assertEquals(400, invalidBody.statusCode());

        // Insufficient balance -> 422
        HttpResponse<String> insufficient = postJson("/api/v1/ledger/debit",
                LedgerDebitRequest.builder().userId(TEST_USER_ID).currency("BTC").amount(new BigDecimal("100.0")).build(), token);
        assertEquals(422, insufficient.statusCode());
    }

    private HttpResponse<String> postJson(String path, Object payload, String token) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();
        return httpClient.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return httpClient.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private String issueUserJwt() {
        return jwtTokenProvider.generateAccessToken(UserPrincipal.builder()
                .id(TEST_USER_ID)
                .uuid("ledger-user-uuid")
                .email("trader@oenexa.org")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .status(AccountStatus.ACTIVE)
                .enabled(true)
                .build());
    }
}
