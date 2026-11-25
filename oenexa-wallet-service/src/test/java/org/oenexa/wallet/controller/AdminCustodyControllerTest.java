package org.oenexa.wallet.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.CustodyVaultEntity;
import org.oenexa.wallet.entity.CustodyVaultEntity.VaultType;
import org.oenexa.wallet.repository.CustodyVaultRepository;
import org.oenexa.wallet.repository.UserRepository;
import org.oenexa.wallet.service.HotColdCustodyService;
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
@DisplayName("AdminCustodyController HTTP RBAC & Integration Test Suite")
class AdminCustodyControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired private UserRepository userRepository;
    @Autowired private CustodyVaultRepository custodyVaultRepository;
    @Autowired private HotColdCustodyService hotColdCustodyService;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        hotColdCustodyService.initDefaultVaultsIfEmpty();
        adminToken = issueJwt("admin@oenexa.com", "ROLE_ADMIN");
        userToken = issueJwt("trader@oenexa.com", "ROLE_USER");
    }

    private String issueJwt(String email, String role) {
        return jwtTokenProvider.generateAccessToken(UserPrincipal.builder()
                .id(1L).uuid("custody-" + role).email(email)
                .authorities(List.of(new SimpleGrantedAuthority(role)))
                .status(AccountStatus.ACTIVE).enabled(true).build());
    }

    @Test
    @DisplayName("Given unauthenticated or non-admin user, When requesting /api/v1/admin/custody/**, Then return 401 or 403")
    void testRbacEnforcement() throws Exception {
        URI vaultsUri = URI.create("http://localhost:" + port + "/api/v1/admin/custody/vaults");
        HttpResponse<String> unauth = httpClient.send(HttpRequest.newBuilder().uri(vaultsUri).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, unauth.statusCode());

        HttpResponse<String> forbidden = httpClient.send(
                HttpRequest.newBuilder().uri(vaultsUri).header("Authorization", "Bearer " + userToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(403, forbidden.statusCode());
    }

    @Test
    @DisplayName("Given ADMIN token, When querying vaults and sweeps, Then return custody state cleanly")
    void testGetVaultsAndSweeps() throws Exception {
        HttpResponse<String> allResp = get("/api/v1/admin/custody/vaults");
        assertEquals(200, allResp.statusCode());
        ApiResponse<List<CustodyVaultResponse>> all = objectMapper.readValue(allResp.body(), new TypeReference<>() {});
        assertFalse(all.getData().isEmpty());

        HttpResponse<String> ethResp = get("/api/v1/admin/custody/vaults/ETH");
        assertEquals(200, ethResp.statusCode());
        ApiResponse<List<CustodyVaultResponse>> eth = objectMapper.readValue(ethResp.body(), new TypeReference<>() {});
        assertTrue(eth.getData().stream().allMatch(v -> "ETH".equals(v.currency())));

        HttpResponse<String> sweepsResp = get("/api/v1/admin/custody/sweeps?currency=USDT");
        assertEquals(200, sweepsResp.statusCode());
        assertTrue(objectMapper.readValue(sweepsResp.body(), new TypeReference<ApiResponse<List<CustodySweepResponse>>>() {}).isSuccess());
    }

    @Test
    @DisplayName("Given ADMIN token, When sweep and rebalance execute with explicit or null body, Then persist custody movements")
    void testExecuteSweepAndRebalance() throws Exception {
        CustodyVaultEntity hotVault = custodyVaultRepository
                .findByVaultTypeAndCurrencyAndBlockchain(VaultType.HOT, "USDT", "Tron").orElseThrow();

        CustodySweepRequest sweepReq = CustodySweepRequest.builder()
                .sourceAddress(hotVault.getAddress()).sourceType("HOT_WALLET").destinationType("COLD")
                .currency("USDT").blockchain("Tron").amount(new BigDecimal("100.000000000000000000")).build();
        HttpResponse<String> sweepResp = httpClient.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/admin/custody/sweep"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(sweepReq)))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, sweepResp.statusCode());

        // Explicit currency rebalance
        HttpResponse<String> rebExplicit = httpClient.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/admin/custody/rebalance"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(new RebalanceCustodyRequest("USDT"))))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, rebExplicit.statusCode());

        // Null-currency & null-body default to USDT
        HttpResponse<String> rebNullBody = httpClient.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/admin/custody/rebalance"))
                .header("Authorization", "Bearer " + adminToken)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, rebNullBody.statusCode());
        ApiResponse<RebalanceCustodyResponse> parsed = objectMapper.readValue(rebNullBody.body(), new TypeReference<>() {});
        assertEquals("USDT", parsed.getData().currency());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return httpClient.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + adminToken).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
