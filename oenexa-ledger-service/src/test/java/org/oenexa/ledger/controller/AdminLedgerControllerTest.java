package org.oenexa.ledger.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.ledger.dto.AuditReconciliationResponse;
import org.oenexa.ledger.dto.LedgerCreditRequest;
import org.oenexa.ledger.dto.LedgerDebitRequest;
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
@DisplayName("AdminLedgerController HTTP Security & Integration Test Suite")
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

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        entryRepository.deleteAll();
        journalRepository.deleteAll();
        accountRepository.deleteAll();
        ledgerService.initDefaultAccountsIfEmpty();
    }

    @Test
    @DisplayName("Given ADMIN JWT, When GET /api/v1/admin/ledger/audit executes, Then return zero-discrepancy audit and block unauthorized roles")
    void testAuditReconciliationEndpointAndRbac() throws Exception {
        // Given
        ledgerService.recordDepositCredit(LedgerCreditRequest.builder()
                .userId(100001L).currency("BTC").amount(new BigDecimal("5.000000000000000000")).build());
        ledgerService.recordWithdrawalDebit(LedgerDebitRequest.builder()
                .userId(100001L).currency("BTC").amount(new BigDecimal("1.250000000000000000")).build());

        String adminJwt = issueJwt(1L, "admin@oenexa.org", "ROLE_ADMIN");
        String traderJwt = issueJwt(2L, "user@oenexa.org", "ROLE_USER");
        URI uri = URI.create("http://localhost:" + port + "/api/v1/admin/ledger/audit?currency=BTC");

        // When / Then: Unauthenticated rejected
        HttpResponse<String> unauth = httpClient.send(HttpRequest.newBuilder().uri(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, unauth.statusCode());

        // Non-admin rejected with 403
        HttpResponse<String> forbidden = httpClient.send(
                HttpRequest.newBuilder().uri(uri).header("Authorization", "Bearer " + traderJwt).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(403, forbidden.statusCode());

        // Admin authorized with 200
        HttpResponse<String> resp = httpClient.send(
                HttpRequest.newBuilder().uri(uri).header("Authorization", "Bearer " + adminJwt).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<AuditReconciliationResponse> apiResp = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertTrue(apiResp.isSuccess());
        assertEquals("BTC", apiResp.getData().currency());
        assertEquals(2, apiResp.getData().totalJournalsChecked());
        assertTrue(apiResp.getData().isBalanced());
        assertEquals(0, apiResp.getData().discrepancy().compareTo(BigDecimal.ZERO));
    }

    private String issueJwt(Long id, String email, String role) {
        return jwtTokenProvider.generateAccessToken(UserPrincipal.builder()
                .id(id)
                .uuid("admin-uuid-" + id)
                .email(email)
                .authorities(List.of(new SimpleGrantedAuthority(role)))
                .status(AccountStatus.ACTIVE)
                .enabled(true)
                .build());
    }
}
