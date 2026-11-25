package org.oenexa.asset.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.repository.AssetNetworkRepository;
import org.oenexa.asset.repository.AssetRepository;
import org.oenexa.asset.repository.FeeScheduleRepository;
import org.oenexa.common.constant.AccountStatus;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("AdminAssetController Integration Tests")
class AdminAssetControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Autowired
    private AssetRepository assetRepository;

    @Autowired
    private AssetNetworkRepository networkRepository;

    @Autowired
    private FeeScheduleRepository feeRepository;

    @Autowired
    private JwtTokenProvider assetJwtTokenProvider;

    private String adminToken;

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/admin/assets";
    }

    @BeforeEach
    void setUp() {
        feeRepository.deleteAll();
        networkRepository.deleteAll();
        assetRepository.deleteAll();
        adminToken = generateToken("ROLE_ADMIN");
    }

    private String generateToken(String role) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(1L)
                .uuid(UUID.randomUUID().toString())
                .email("ops@oenexa.com")
                .authorities(List.of(new SimpleGrantedAuthority(role)))
                .enabled(true)
                .status(AccountStatus.ACTIVE)
                .build();
        return assetJwtTokenProvider.generateAccessToken(principal);
    }

    private HttpRequest.Builder authorizedRequest(String suffix) {
        return HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + suffix))
                .header("Authorization", "Bearer " + adminToken);
    }

    @Test
    @DisplayName("Given unauthenticated or non-admin request, When accessing admin endpoints, Then return 401 or 403")
    void testAdminSecurityEnforcement() throws Exception {
        // Given - unauthenticated request
        HttpRequest noAuth = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/stats"))
                .GET()
                .build();

        // When & Then - 401 Unauthorized
        HttpResponse<String> unauthResp = httpClient.send(noAuth, HttpResponse.BodyHandlers.ofString());
        assertEquals(401, unauthResp.statusCode());

        // Given - ROLE_USER token
        String userToken = generateToken("ROLE_USER");
        HttpRequest userAuth = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/stats"))
                .header("Authorization", "Bearer " + userToken)
                .GET()
                .build();

        // When & Then - 403 Forbidden
        HttpResponse<String> forbiddenResp = httpClient.send(userAuth, HttpResponse.BodyHandlers.ofString());
        assertEquals(403, forbiddenResp.statusCode());
    }

    @Test
    @DisplayName("POST /api/v1/admin/assets - create asset")
    void testCreateAsset() throws Exception {
        CreateAssetRequest request = CreateAssetRequest.builder()
                .symbol("ETH")
                .name("Ethereum")
                .decimals(18)
                .minDeposit(new BigDecimal("0.005"))
                .minWithdrawal(new BigDecimal("0.01"))
                .isBaseQuote(false)
                .build();

        HttpRequest httpRequest = authorizedRequest("")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(request)))
                .build();

        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(201, response.statusCode());
        AssetResponse asset = objectMapper.readValue(response.body(), AssetResponse.class);
        assertEquals("ETH", asset.getSymbol());
        assertEquals(18, asset.getDecimals());
    }

    @Test
    @DisplayName("POST /api/v1/admin/assets/ETH/networks - configure network")
    void testConfigureNetwork() throws Exception {
        CreateAssetRequest assetReq = CreateAssetRequest.builder()
                .symbol("ETH")
                .name("Ethereum")
                .decimals(18)
                .build();

        httpClient.send(
                authorizedRequest("").header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(assetReq))).build(),
                HttpResponse.BodyHandlers.ofString());

        ConfigureNetworkRequest netReq = ConfigureNetworkRequest.builder()
                .blockchain("ETHEREUM")
                .networkName("Ethereum Mainnet (ERC-20)")
                .contractAddress(null)
                .decimals(18)
                .minDeposit(new BigDecimal("0.005"))
                .minWithdrawal(new BigDecimal("0.01"))
                .withdrawalFee(new BigDecimal("0.002"))
                .confirmationCount(12)
                .memoRequired(false)
                .build();

        HttpResponse<String> response = httpClient.send(
                authorizedRequest("/ETH/networks").header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(netReq))).build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(201, response.statusCode());
        AssetNetworkResponse network = objectMapper.readValue(response.body(), AssetNetworkResponse.class);
        assertEquals("ETHEREUM", network.getBlockchain());
        assertEquals(18, network.getDecimals());
    }

    @Test
    @DisplayName("PUT /api/v1/admin/assets/ETH/fees - configure fees")
    void testConfigureFees() throws Exception {
        CreateAssetRequest assetReq = CreateAssetRequest.builder()
                .symbol("ETH")
                .name("Ethereum")
                .decimals(18)
                .build();

        httpClient.send(
                authorizedRequest("").header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(assetReq))).build(),
                HttpResponse.BodyHandlers.ofString());

        ConfigureFeesRequest feeReq = ConfigureFeesRequest.builder()
                .tier("VIP1")
                .makerFeePercent(new BigDecimal("0.0100"))
                .takerFeePercent(new BigDecimal("0.0300"))
                .fixedWithdrawalFee(new BigDecimal("0.002"))
                .percentageWithdrawalFee(BigDecimal.ZERO)
                .build();

        HttpResponse<String> response = httpClient.send(
                authorizedRequest("/ETH/fees").header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(feeReq))).build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        FeeScheduleResponse fee = objectMapper.readValue(response.body(), FeeScheduleResponse.class);
        assertEquals("VIP1", fee.getTier());
        assertEquals(new BigDecimal("0.0300"), fee.getTakerFeePercent());
    }

    @Test
    @DisplayName("PATCH status endpoints - toggle statuses")
    void testStatusEndpoints() throws Exception {
        CreateAssetRequest assetReq = CreateAssetRequest.builder()
                .symbol("SOL")
                .name("Solana")
                .decimals(9)
                .build();

        httpClient.send(
                authorizedRequest("").header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(assetReq))).build(),
                HttpResponse.BodyHandlers.ofString());

        HttpResponse<String> resDeposit = httpClient.send(
                authorizedRequest("/SOL/deposit?status=DISABLED").method("PATCH", HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resDeposit.statusCode());
        AssetResponse asset = objectMapper.readValue(resDeposit.body(), AssetResponse.class);
        assertEquals(AssetStatus.DISABLED, asset.getDepositStatus());
    }

    @Test
    @DisplayName("Admin Endpoints: enable, disable, update contracts, update metadata, listings, stats, import sync")
    void testAdminGlobalRegistryEndpoints() throws Exception {
        HttpResponse<String> syncResp = httpClient.send(
                authorizedRequest("/import/sync").POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, syncResp.statusCode());

        HttpResponse<String> disResp = httpClient.send(
                authorizedRequest("/BTC/disable").method("PATCH", HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, disResp.statusCode());
        AssetResponse disabledBtc = objectMapper.readValue(disResp.body(), AssetResponse.class);
        assertEquals("SUSPENDED", disabledBtc.getProjectStatus());

        HttpResponse<String> enResp = httpClient.send(
                authorizedRequest("/BTC/enable").method("PATCH", HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, enResp.statusCode());
        AssetResponse enabledBtc = objectMapper.readValue(enResp.body(), AssetResponse.class);
        assertEquals("ACTIVE", enabledBtc.getProjectStatus());

        UpdateContractRequest contractReq = UpdateContractRequest.builder()
                .networkId("OPTIMISM")
                .contractAddress("0x2345678901234567890123456789012345678901")
                .tokenStandard("ERC20")
                .decimals(18)
                .build();
        HttpResponse<String> contractResp = httpClient.send(
                authorizedRequest("/ETH/contracts").header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(contractReq))).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, contractResp.statusCode());

        UpdateMetadataRequest metaReq = UpdateMetadataRequest.builder()
                .description("Bitcoin: Digital Gold and Global Settlement Layer")
                .category("Store of Value")
                .build();
        HttpResponse<String> metaResp = httpClient.send(
                authorizedRequest("/BTC/metadata").header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(metaReq))).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, metaResp.statusCode());

        HttpResponse<String> listResp = httpClient.send(
                authorizedRequest("/listings?symbol=BTC").GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, listResp.statusCode());

        HttpResponse<String> statsResp = httpClient.send(
                authorizedRequest("/stats").GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, statsResp.statusCode());
        AssetPlatformStatsResponse stats = objectMapper.readValue(statsResp.body(), AssetPlatformStatsResponse.class);
        assertTrue(stats.getTotalAssets() > 0);
        assertTrue(stats.getSupportedNetworks() > 0);
    }
}
