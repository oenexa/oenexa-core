package org.oenexa.asset.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.asset.dto.AssetNetworkResponse;
import org.oenexa.asset.dto.AssetResponse;
import org.oenexa.asset.dto.CoinDetailResponse;
import org.oenexa.asset.dto.ConfigureNetworkRequest;
import org.oenexa.asset.dto.CreateAssetRequest;
import org.oenexa.asset.repository.AssetNetworkRepository;
import org.oenexa.asset.repository.AssetRepository;
import org.oenexa.asset.repository.FeeScheduleRepository;
import org.oenexa.asset.service.AssetService;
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
import java.util.Map;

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

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/assets";
    }

    @BeforeEach
    void setUp() {
        feeRepository.deleteAll();
        networkRepository.deleteAll();
        assetRepository.deleteAll();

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
        assertEquals(8, asset.getDecimals());
        assertEquals(1, asset.getNetworks().size());
        assertEquals("BITCOIN", asset.getNetworks().get(0).getBlockchain());
    }

    @Test
    @DisplayName("GET /api/v1/assets/UNKNOWN - returns 404")
    void testGetUnknownAsset() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/UNKNOWN"))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(404, response.statusCode());
    }

    @Test
    @DisplayName("POST /api/v1/assets/BTC/validate-deposit - valid deposit")
    void testValidateDepositValid() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/BTC/validate-deposit?blockchain=BITCOIN&amount=0.05"))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        Map<String, Object> body = objectMapper.readValue(response.body(), new TypeReference<Map<String, Object>>() {});
        assertEquals(Boolean.TRUE, body.get("valid"));
    }

    @Test
    @DisplayName("POST /api/v1/assets/BTC/validate-deposit - invalid deposit below minimum")
    void testValidateDepositInvalidAmount() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/BTC/validate-deposit?blockchain=BITCOIN&amount=0.00001"))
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
}
