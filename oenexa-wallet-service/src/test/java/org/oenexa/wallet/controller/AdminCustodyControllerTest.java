package org.oenexa.wallet.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.CustodyVaultEntity;
import org.oenexa.wallet.entity.CustodyVaultEntity.VaultType;
import org.oenexa.wallet.repository.CustodyVaultRepository;
import org.oenexa.wallet.repository.UserRepository;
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
@DisplayName("AdminCustodyController HTTP Integration Test Suite")
class AdminCustodyControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustodyVaultRepository custodyVaultRepository;

    @Autowired
    private org.oenexa.wallet.service.HotColdCustodyService hotColdCustodyService;

    private String authToken;

    @BeforeEach
    void setUp() throws Exception {
        userRepository.deleteAll();
        hotColdCustodyService.initDefaultVaultsIfEmpty();
        authToken = getAuthToken("admin-custody@oenexa.com");
    }

    private String getAuthToken(String email) throws Exception {
        RegisterRequest registerRequest = new RegisterRequest(email, "password123");
        HttpRequest authReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(registerRequest)))
                .build();

        HttpResponse<String> authResp = httpClient.send(authReq, HttpResponse.BodyHandlers.ofString());
        AuthResponse authResponse = objectMapper.readValue(authResp.body(), AuthResponse.class);
        return authResponse.getToken();
    }

    @Test
    @DisplayName("Should retrieve all institutional custody vaults via GET /api/v1/admin/custody/vaults")
    void testGetAllVaults() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/admin/custody/vaults"))
                .header("Authorization", "Bearer " + authToken)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<List<CustodyVaultResponse>> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );
        assertTrue(apiResp.isSuccess());
        assertNotNull(apiResp.getData());
        assertFalse(apiResp.getData().isEmpty());
    }

    @Test
    @DisplayName("Should retrieve vaults filtered by currency via GET /api/v1/admin/custody/vaults/{currency}")
    void testGetVaultsByCurrency() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/admin/custody/vaults/ETH"))
                .header("Authorization", "Bearer " + authToken)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<List<CustodyVaultResponse>> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );
        assertTrue(apiResp.isSuccess());
        assertTrue(apiResp.getData().stream().allMatch(v -> "ETH".equals(v.currency())));
    }

    @Test
    @DisplayName("Should execute sweep via POST /api/v1/admin/custody/sweep")
    void testExecuteSweep() throws Exception {
        CustodyVaultEntity hotVault = custodyVaultRepository
                .findByVaultTypeAndCurrencyAndBlockchain(VaultType.HOT, "USDT", "Tron")
                .orElseThrow();

        CustodySweepRequest sweepReq = CustodySweepRequest.builder()
                .sourceAddress(hotVault.getAddress())
                .sourceType("HOT_WALLET")
                .destinationType("COLD")
                .currency("USDT")
                .blockchain("Tron")
                .amount(new BigDecimal("100.000000000000000000"))
                .build();

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/admin/custody/sweep"))
                .header("Authorization", "Bearer " + authToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(sweepReq)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<CustodySweepResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );
        assertTrue(apiResp.isSuccess());
        assertEquals("CONFIRMED", apiResp.getData().status());
        assertEquals(new BigDecimal("100.000000000000000000"), apiResp.getData().amount());
    }

    @Test
    @DisplayName("Should trigger 95/5 rebalancing check via POST /api/v1/admin/custody/rebalance")
    void testRebalanceCustody() throws Exception {
        RebalanceCustodyRequest rebalanceReq = new RebalanceCustodyRequest("USDT");

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/admin/custody/rebalance"))
                .header("Authorization", "Bearer " + authToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(rebalanceReq)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<RebalanceCustodyResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );
        assertTrue(apiResp.isSuccess());
        assertEquals("USDT", apiResp.getData().currency());
        assertNotNull(apiResp.getData().totalVaultBalance());
    }

    @Test
    @DisplayName("Should retrieve sweeps history via GET /api/v1/admin/custody/sweeps")
    void testGetSweeps() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/admin/custody/sweeps"))
                .header("Authorization", "Bearer " + authToken)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<List<CustodySweepResponse>> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );
        assertTrue(apiResp.isSuccess());
        assertNotNull(apiResp.getData());
    }
}
