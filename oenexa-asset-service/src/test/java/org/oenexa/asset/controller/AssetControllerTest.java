package org.oenexa.asset.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.repository.AssetNetworkRepository;
import org.oenexa.asset.repository.AssetRepository;
import org.oenexa.asset.repository.FeeScheduleRepository;
import org.oenexa.asset.service.AssetService;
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
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("AssetController Integration Tests")
class AssetControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired
    private AssetService assetService;

    @Autowired
    private AssetRepository assetRepository;

    @Autowired
    private AssetNetworkRepository networkRepository;

    @Autowired
    private FeeScheduleRepository feeRepository;

    @Autowired
    private JwtTokenProvider assetJwtTokenProvider;

    private String userToken;

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/assets";
    }

    private String getCleanApiUrl() {
        return "http://localhost:" + port + "/api/assets";
    }

    @BeforeEach
    void setUp() {
        feeRepository.deleteAll();
        networkRepository.deleteAll();
        assetRepository.deleteAll();

        userToken = assetJwtTokenProvider.generateAccessToken(UserPrincipal.builder()
                .id(10L)
                .uuid(UUID.randomUUID().toString())
                .email("trader@oenexa.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .enabled(true)
                .status(AccountStatus.ACTIVE)
                .build());

        // Seed BTC
        assetService.createAsset(CreateAssetRequest.builder()
                .symbol("BTC")
                .name("Bitcoin")
                .decimals(8)
                .minDeposit(new BigDecimal("0.0001"))
                .minWithdrawal(new BigDecimal("0.0008"))
                .build());

        assetService.configureNetwork("BTC", ConfigureNetworkRequest.builder()
                .blockchain("BITCOIN")
                .networkName("Bitcoin Native SegWit")
                .decimals(8)
                .minDeposit(new BigDecimal("0.0001"))
                .minWithdrawal(new BigDecimal("0.0008"))
                .withdrawalFee(new BigDecimal("0.0002"))
                .confirmationCount(2)
                .build());
    }

    @Test
    @DisplayName("GET /api/v1/assets - list all assets")
    void testGetAllAssets() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl()))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        List<AssetResponse> assets = objectMapper.readValue(response.body(), new TypeReference<List<AssetResponse>>() {});
        assertFalse(assets.isEmpty());
        assertEquals("BTC", assets.get(0).getSymbol());
    }

    @Test
    @DisplayName("GET /api/assets - list all assets using clean public API route")
    void testGetCleanApiAssets() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getCleanApiUrl()))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        List<AssetResponse> assets = objectMapper.readValue(response.body(), new TypeReference<List<AssetResponse>>() {});
        assertFalse(assets.isEmpty());
        assertEquals("BTC", assets.get(0).getSymbol());
    }

    @Test
    @DisplayName("GET /api/v1/assets/BTC - get asset by symbol")
    void testGetAssetBySymbol() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/BTC"))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        AssetResponse asset = objectMapper.readValue(response.body(), AssetResponse.class);
        assertEquals("BTC", asset.getSymbol());
        assertEquals("Bitcoin", asset.getName());
    }

    @Test
    @DisplayName("GET /api/v1/assets/BTC/networks - get asset networks")
    void testGetAssetNetworks() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/BTC/networks"))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        List<AssetNetworkResponse> networks = objectMapper.readValue(response.body(), new TypeReference<List<AssetNetworkResponse>>() {});
        assertEquals(1, networks.size());
        assertEquals("BITCOIN", networks.get(0).getBlockchain());
    }

    @Test
    @DisplayName("POST /api/v1/assets/BTC/validate-deposit - requires authentication and validates deposit")
    void testValidateDepositValid() throws Exception {
        HttpRequest unauthenticated = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/BTC/validate-deposit?blockchain=BITCOIN&amount=0.001"))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        assertEquals(401, httpClient.send(unauthenticated, HttpResponse.BodyHandlers.ofString()).statusCode());

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/BTC/validate-deposit?blockchain=BITCOIN&amount=0.001"))
                .header("Authorization", "Bearer " + userToken)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        Map<?, ?> body = objectMapper.readValue(response.body(), Map.class);
        assertTrue((Boolean) body.get("valid"));
    }

    @Test
    @DisplayName("POST /api/v1/assets/BTC/validate-deposit - invalid amount throws 400")
    void testValidateDepositInvalidAmount() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/BTC/validate-deposit?blockchain=BITCOIN&amount=0.00001"))
                .header("Authorization", "Bearer " + userToken)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(400, response.statusCode());
    }

    @Test
    @DisplayName("GET /api/v1/assets/coins - list all listed coins with deep metadata and live market data")
    void testGetListedCoinsEndpoint() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/coins"))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        List<CoinDetailResponse> coins = objectMapper.readValue(response.body(), new TypeReference<List<CoinDetailResponse>>() {});
        assertNotNull(coins);
        assertFalse(coins.isEmpty());

        CoinDetailResponse btc = coins.stream().filter(c -> "BTC".equals(c.getSymbol())).findFirst().orElse(null);
        assertNotNull(btc);
        assertEquals("Bitcoin", btc.getName());
        assertNotNull(btc.getCurrentPriceUsd());
    }

    @Test
    @DisplayName("GET /api/v1/assets/coins/BTC - get coin detail with website, launch date, and logo")
    void testGetCoinDetailEndpoint() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/coins/BTC"))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        CoinDetailResponse coin = objectMapper.readValue(response.body(), CoinDetailResponse.class);
        assertEquals("BTC", coin.getSymbol());
        assertEquals("Bitcoin", coin.getName());
        assertNotNull(coin.getCurrentPriceUsd());
        assertNotNull(coin.getNetworks());
    }

    @Test
    @DisplayName("GET /api/assets/markets, /trending, /gainers, /losers, /search, /networks, /contracts, /market-cap")
    void testGlobalAssetRegistryPublicEndpoints() throws Exception {
        // Trigger discovery to populate ecosystem assets
        assetService.triggerDiscoverySync();

        // 1. Markets
        HttpResponse<String> mktResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getCleanApiUrl() + "/markets")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, mktResp.statusCode());

        // 2. Trending
        HttpResponse<String> trendResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getCleanApiUrl() + "/trending")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, trendResp.statusCode());

        // 3. Gainers & Losers
        HttpResponse<String> gainerResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getCleanApiUrl() + "/gainers")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, gainerResp.statusCode());

        HttpResponse<String> loserResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getCleanApiUrl() + "/losers")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, loserResp.statusCode());

        // 4. Search
        HttpResponse<String> searchResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getCleanApiUrl() + "/search?q=Bit")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, searchResp.statusCode());
        List<AssetResponse> searchResults = objectMapper.readValue(searchResp.body(), new TypeReference<List<AssetResponse>>() {});
        assertFalse(searchResults.isEmpty());
        assertTrue(searchResults.stream().anyMatch(a -> "BTC".equals(a.getSymbol())));

        // 5. Networks
        HttpResponse<String> netResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getCleanApiUrl() + "/networks")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, netResp.statusCode());
        List<BlockchainNetworkResponse> nets = objectMapper.readValue(netResp.body(), new TypeReference<List<BlockchainNetworkResponse>>() {});
        assertTrue(nets.size() >= 10);

        // 6. Contracts
        HttpResponse<String> contractResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getCleanApiUrl() + "/contracts")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, contractResp.statusCode());

        // 7. Market Cap
        HttpResponse<String> mcapResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getCleanApiUrl() + "/market-cap")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, mcapResp.statusCode());
    }
}
