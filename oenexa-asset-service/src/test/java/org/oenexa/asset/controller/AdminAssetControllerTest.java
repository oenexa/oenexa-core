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
@DisplayName("AdminAssetController Integration Tests")
class AdminAssetControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired
    private AssetRepository assetRepository;

    @Autowired
    private AssetNetworkRepository networkRepository;

    @Autowired
    private FeeScheduleRepository feeRepository;

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/admin/assets";
    }

    @BeforeEach
    void setUp() {
        feeRepository.deleteAll();
        networkRepository.deleteAll();
        assetRepository.deleteAll();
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

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl()))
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
        // Pre-create ETH
        CreateAssetRequest assetReq = CreateAssetRequest.builder()
                .symbol("ETH")
                .name("Ethereum")
                .decimals(18)
                .build();

        HttpRequest createReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(assetReq)))
                .build();
        httpClient.send(createReq, HttpResponse.BodyHandlers.ofString());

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

        HttpRequest netHttpRequest = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/ETH/networks"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(netReq)))
                .build();

        HttpResponse<String> response = httpClient.send(netHttpRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(201, response.statusCode());
        AssetNetworkResponse network = objectMapper.readValue(response.body(), AssetNetworkResponse.class);
        assertEquals("ETHEREUM", network.getBlockchain());
        assertEquals(18, network.getDecimals());
    }

    @Test
    @DisplayName("PUT /api/v1/admin/assets/ETH/fees - configure fees")
    void testConfigureFees() throws Exception {
        // Pre-create ETH
        CreateAssetRequest assetReq = CreateAssetRequest.builder()
                .symbol("ETH")
                .name("Ethereum")
                .decimals(18)
                .build();

        HttpRequest createReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(assetReq)))
                .build();
        httpClient.send(createReq, HttpResponse.BodyHandlers.ofString());

        ConfigureFeesRequest feeReq = ConfigureFeesRequest.builder()
                .tier("VIP1")
                .makerFeePercent(new BigDecimal("0.0100"))
                .takerFeePercent(new BigDecimal("0.0300"))
                .fixedWithdrawalFee(new BigDecimal("0.002"))
                .percentageWithdrawalFee(BigDecimal.ZERO)
                .build();

        HttpRequest feeHttpRequest = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/ETH/fees"))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(feeReq)))
                .build();

        HttpResponse<String> response = httpClient.send(feeHttpRequest, HttpResponse.BodyHandlers.ofString());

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

        HttpRequest createReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(assetReq)))
                .build();
        httpClient.send(createReq, HttpResponse.BodyHandlers.ofString());

        HttpRequest patchDeposit = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/SOL/deposit?status=DISABLED"))
                .method("PATCH", HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> resDeposit = httpClient.send(patchDeposit, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resDeposit.statusCode());
        AssetResponse asset = objectMapper.readValue(resDeposit.body(), AssetResponse.class);
        assertEquals(org.oenexa.asset.entity.AssetStatus.DISABLED, asset.getDepositStatus());
    }

    @Test
    @DisplayName("Admin Endpoints: enable, disable, update contracts, update metadata, listings, stats, import sync")
    void testAdminGlobalRegistryEndpoints() throws Exception {
        // 1. Trigger Import/Sync
        HttpRequest syncReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/import/sync"))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> syncResp = httpClient.send(syncReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, syncResp.statusCode());

        // 2. Disable Asset
        HttpResponse<String> disResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getBaseUrl() + "/BTC/disable")).method("PATCH", HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, disResp.statusCode());
        AssetResponse disabledBtc = objectMapper.readValue(disResp.body(), AssetResponse.class);
        assertEquals("SUSPENDED", disabledBtc.getProjectStatus());

        // 3. Enable Asset
        HttpResponse<String> enResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getBaseUrl() + "/BTC/enable")).method("PATCH", HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, enResp.statusCode());
        AssetResponse enabledBtc = objectMapper.readValue(enResp.body(), AssetResponse.class);
        assertEquals("ACTIVE", enabledBtc.getProjectStatus());

        // 4. Update Contract
        UpdateContractRequest contractReq = UpdateContractRequest.builder()
                .networkId("OPTIMISM")
                .contractAddress("0x2345678901234567890123456789012345678901")
                .tokenStandard("ERC20")
                .decimals(18)
                .build();
        HttpResponse<String> contractResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getBaseUrl() + "/ETH/contracts"))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(contractReq))).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, contractResp.statusCode());

        // 5. Update Metadata
        UpdateMetadataRequest metaReq = UpdateMetadataRequest.builder()
                .description("Bitcoin: Digital Gold and Global Settlement Layer")
                .category("Store of Value")
                .build();
        HttpResponse<String> metaResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getBaseUrl() + "/BTC/metadata"))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(metaReq))).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, metaResp.statusCode());

        // 6. Listings
        HttpResponse<String> listResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getBaseUrl() + "/listings?symbol=BTC")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, listResp.statusCode());

        // 7. Stats
        HttpResponse<String> statsResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(getBaseUrl() + "/stats")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, statsResp.statusCode());
        AssetPlatformStatsResponse stats = objectMapper.readValue(statsResp.body(), AssetPlatformStatsResponse.class);
        assertTrue(stats.getTotalAssets() > 0);
        assertTrue(stats.getSupportedNetworks() > 0);
    }
}
