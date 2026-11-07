package org.oenexa.ledger.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.ledger.dto.AuditReconciliationResponse;
import org.oenexa.ledger.dto.LedgerCreditRequest;
import org.oenexa.ledger.dto.LedgerDebitRequest;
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

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("AdminLedgerController HTTP Integration Test Suite")
class AdminLedgerControllerTest {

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

    @BeforeEach
    void setUp() {
        entryRepository.deleteAll();
        journalRepository.deleteAll();
        accountRepository.deleteAll();
        ledgerService.initDefaultAccountsIfEmpty();
    }

    @Test
    @DisplayName("Should execute Zero-Discrepancy audit reconciliation via GET /api/v1/admin/ledger/audit")
    void testAuditReconciliationEndpoint() throws Exception {
        // Post credit and debit
        ledgerService.recordDepositCredit(LedgerCreditRequest.builder()
                .userId(100001L).currency("BTC").amount(new BigDecimal("5.000000000000000000")).build());

        ledgerService.recordWithdrawalDebit(LedgerDebitRequest.builder()
                .userId(100001L).currency("BTC").amount(new BigDecimal("1.250000000000000000")).build());

        HttpRequest httpReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/admin/ledger/audit?currency=BTC"))
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(httpReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<AuditReconciliationResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );

        assertTrue(apiResp.isSuccess());
        assertEquals("BTC", apiResp.getData().currency());
        assertEquals(2, apiResp.getData().totalJournalsChecked());
        assertTrue(apiResp.getData().isBalanced());
        assertEquals(0, apiResp.getData().discrepancy().compareTo(BigDecimal.ZERO));
    }
}
