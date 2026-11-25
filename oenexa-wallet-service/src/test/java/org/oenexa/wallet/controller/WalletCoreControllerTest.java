package org.oenexa.wallet.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.User;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;
import org.oenexa.wallet.repository.UserRepository;
import org.oenexa.wallet.service.WalletService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
@DisplayName("Wallet Core CRUD, Balance Lock & Transfer HTTP BDD Test Suite")
class WalletCoreControllerTest {

    @org.springframework.boot.test.web.server.LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired private UserRepository userRepository;
    @Autowired private WalletService walletService;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    private String getAuthToken(String email) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(new RegisterRequest(email, "password123"))))
                .build();
        return objectMapper.readValue(httpClient.send(req, HttpResponse.BodyHandlers.ofString()).body(), AuthResponse.class).getToken();
    }

    @Test
    @DisplayName("Given wallet creation, duplicate conflict, and validation error requests, When POST /api/v1/wallets executes, Then return 201, 409, and 400")
    void testCreateWallet_LifecycleAndErrors() throws Exception {
        String token = getAuthToken("create-core@test.com");
        User user = userRepository.findByEmail("create-core@test.com").orElseThrow();
        CreateWalletRequest req = CreateWalletRequest.builder().userId(user.getId()).walletType(WalletType.SPOT).currency("BTC").isDefault(true).build();

        HttpResponse<String> created = post("/api/v1/wallets", req, token);
        assertEquals(201, created.statusCode());
        HttpResponse<String> duplicate = post("/api/v1/wallets", req, token);
        assertEquals(409, duplicate.statusCode());
        HttpResponse<String> invalid = post("/api/v1/wallets", CreateWalletRequest.builder().userId(user.getId()).walletType(WalletType.CRYPTO).currency("").build(), token);
        assertEquals(400, invalid.statusCode());
    }

    @Test
    @DisplayName("Given existing and missing wallets, When GET/PATCH endpoints invoked, Then return wallet, balances, filtered lists, and 404")
    void testWalletLookupAndStatusEndpoints() throws Exception {
        String token = getAuthToken("lookup-core@test.com");
        User user = userRepository.findByEmail("lookup-core@test.com").orElseThrow();
        WalletResponse spot = walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.SPOT, "ETH", true));
        walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.FUTURES, "BTC", false));
        walletService.addBalance(user.getId(), "ETH", BigDecimal.valueOf(25));

        assertEquals(200, get("/api/v1/wallets/id/" + spot.getId(), token).statusCode());
        assertEquals(404, get("/api/v1/wallets/id/999999", token).statusCode());
        assertEquals(200, get("/api/v1/wallets/uuid/" + spot.getUuid(), token).statusCode());
        assertEquals(200, get("/api/v1/wallets/id/" + spot.getId() + "/balance", token).statusCode());
        assertEquals(200, get("/api/v1/wallets/user/" + user.getId() + "?type=FUTURES", token).statusCode());
        assertEquals(200, get("/api/v1/wallets/user/" + user.getId(), token).statusCode());

        HttpResponse<String> legacyList = get("/api/v1/wallets/" + user.getId(), token);
        assertEquals(200, legacyList.statusCode());
        assertFalse(objectMapper.readValue(legacyList.body(), new TypeReference<List<WalletEntity>>() {}).isEmpty());

        HttpRequest patchReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/id/" + spot.getId() + "/status"))
                .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(new UpdateWalletStatusRequest(WalletStatus.FROZEN))))
                .build();
        assertEquals(200, httpClient.send(patchReq, HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    @Test
    @DisplayName("Given unauthenticated request, When accessing protected wallet API, Then return HTTP 401 Unauthorized")
    void testUnauthenticatedRejectedWith401() throws Exception {
        HttpResponse<String> resp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create("http://localhost:" + port + "/api/v1/wallets/1")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, resp.statusCode());
    }

    @Test
    @DisplayName("Given active wallets with balance, When lock, unlock, transfer, and transaction endpoints execute, Then update ledger atomically")
    void testLockUnlockTransferAndTransactionsEndpoints() throws Exception {
        String token = getAuthToken("transfer-core@test.com");
        User user = userRepository.findByEmail("transfer-core@test.com").orElseThrow();
        WalletResponse spot = walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.SPOT, "USD", true));
        walletService.addBalance(user.getId(), "USD", BigDecimal.valueOf(200));
        WalletResponse bot = walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.BOT, "USD", false));

        HttpResponse<String> lockResp = post("/api/v1/wallets/id/" + spot.getId() + "/lock", new LockBalanceRequest(BigDecimal.valueOf(30), "Order"), token);
        assertEquals(200, lockResp.statusCode());
        ApiResponse<WalletBalanceResponse> lockedBody = objectMapper.readValue(lockResp.body(), new TypeReference<>() {});
        assertEquals(0, BigDecimal.valueOf(30).compareTo(lockedBody.getData().getLocked()));

        HttpResponse<String> unlockResp = post("/api/v1/wallets/id/" + spot.getId() + "/unlock", new UnlockBalanceRequest(BigDecimal.valueOf(10), "Cancel"), token);
        assertEquals(200, unlockResp.statusCode());

        HttpResponse<String> xferResp = post("/api/v1/wallets/transfer",
                WalletTransferRequest.builder().fromWalletId(spot.getId()).toWalletId(bot.getId()).amount(BigDecimal.valueOf(80)).description("Bot").build(), token);
        assertEquals(200, xferResp.statusCode());

        HttpResponse<String> txResp = get("/api/v1/wallets/id/" + spot.getId() + "/transactions", token);
        assertEquals(200, txResp.statusCode());
        ApiResponse<List<WalletTransactionResponse>> txs = objectMapper.readValue(txResp.body(), new TypeReference<>() {});
        assertFalse(txs.getData().isEmpty());
    }

    private HttpResponse<String> post(String path, Object body, String token) throws Exception {
        return httpClient.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        return httpClient.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
