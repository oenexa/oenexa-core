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
@DisplayName("WalletController BDD Test Suite")
class WalletControllerTest {

    @org.springframework.boot.test.web.server.LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletService walletService;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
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
    @DisplayName("Given valid CreateWalletRequest, When POST /api/v1/wallets is executed, Then returns HTTP 201 with created wallet")
    void testCreateWallet_Success() throws Exception {
        // Given: authenticated user token
        String token = getAuthToken("create-wallet@test.com");
        User user = userRepository.findByEmail("create-wallet@test.com").orElseThrow();

        CreateWalletRequest request = CreateWalletRequest.builder()
                .userId(user.getId())
                .walletType(WalletType.SPOT)
                .currency("BTC")
                .isDefault(true)
                .build();

        // When: POST /api/v1/wallets is executed
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(request)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then: returns HTTP 201 Created with WalletResponse
        assertEquals(201, resp.statusCode());
        ApiResponse<WalletResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<WalletResponse>>() {});
        assertTrue(apiResp.isSuccess());
        assertNotNull(apiResp.getData().getId());
        assertEquals("BTC", apiResp.getData().getCurrency());
        assertEquals(WalletType.SPOT, apiResp.getData().getWalletType());
    }

    @Test
    @DisplayName("Given duplicate CreateWalletRequest, When POST /api/v1/wallets is executed, Then returns HTTP 409 Conflict")
    void testCreateWallet_Duplicate() throws Exception {
        // Given: wallet already created
        String token = getAuthToken("dup-wallet@test.com");
        User user = userRepository.findByEmail("dup-wallet@test.com").orElseThrow();

        CreateWalletRequest request = CreateWalletRequest.builder()
                .userId(user.getId())
                .walletType(WalletType.FIAT)
                .currency("USD")
                .build();
        walletService.createWallet(request);

        // When: identical wallet creation is requested again
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(request)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then: returns HTTP 409 Conflict
        assertEquals(409, resp.statusCode());
    }

    @Test
    @DisplayName("Given invalid request body with missing currency, When POST /api/v1/wallets is executed, Then returns HTTP 400 Bad Request")
    void testCreateWallet_ValidationFailure() throws Exception {
        String token = getAuthToken("invalid-wallet@test.com");
        User user = userRepository.findByEmail("invalid-wallet@test.com").orElseThrow();

        CreateWalletRequest invalidReq = CreateWalletRequest.builder()
                .userId(user.getId())
                .walletType(WalletType.CRYPTO)
                .currency("") // blank currency
                .build();

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(invalidReq)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(400, resp.statusCode());
    }

    @Test
    @DisplayName("Given existing wallet ID, When GET /api/v1/wallets/id/{id} is executed, Then returns HTTP 200 with wallet")
    void testGetWalletById_Success() throws Exception {
        String token = getAuthToken("get-id@test.com");
        User user = userRepository.findByEmail("get-id@test.com").orElseThrow();

        WalletResponse created = walletService.createWallet(
                new CreateWalletRequest(user.getId(), WalletType.EARN, "ETH", false));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/id/" + created.getId()))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<WalletResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<WalletResponse>>() {});
        assertEquals(created.getId(), apiResp.getData().getId());
    }

    @Test
    @DisplayName("Given non-existent wallet ID, When GET /api/v1/wallets/id/{id} is executed, Then returns HTTP 404 Not Found")
    void testGetWalletById_NotFound() throws Exception {
        String token = getAuthToken("notfound-wallet@test.com");

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/id/999999"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(404, resp.statusCode());
    }

    @Test
    @DisplayName("Given existing wallet UUID, When GET /api/v1/wallets/uuid/{uuid} is executed, Then returns HTTP 200 with wallet")
    void testGetWalletByUuid_Success() throws Exception {
        String token = getAuthToken("uuid-wallet@test.com");
        User user = userRepository.findByEmail("uuid-wallet@test.com").orElseThrow();

        WalletResponse created = walletService.createWallet(
                new CreateWalletRequest(user.getId(), WalletType.REWARDS, "POINTS", false));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/uuid/" + created.getUuid()))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<WalletResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<WalletResponse>>() {});
        assertEquals(created.getUuid(), apiResp.getData().getUuid());
    }

    @Test
    @DisplayName("Given wallet ID, When GET /api/v1/wallets/id/{id}/balance is executed, Then returns HTTP 200 with balance breakdown")
    void testGetWalletBalance_Success() throws Exception {
        String token = getAuthToken("balance-wallet@test.com");
        User user = userRepository.findByEmail("balance-wallet@test.com").orElseThrow();

        WalletResponse created = walletService.createWallet(
                new CreateWalletRequest(user.getId(), WalletType.SPOT, "SOL", true));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/id/" + created.getId() + "/balance"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<WalletBalanceResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<WalletBalanceResponse>>() {});
        assertEquals("SOL", apiResp.getData().getCurrency());
    }

    @Test
    @DisplayName("Given valid status update, When PATCH /api/v1/wallets/id/{id}/status is executed, Then returns HTTP 200 with updated status")
    void testUpdateWalletStatus_Success() throws Exception {
        String token = getAuthToken("status-wallet@test.com");
        User user = userRepository.findByEmail("status-wallet@test.com").orElseThrow();

        WalletResponse created = walletService.createWallet(
                new CreateWalletRequest(user.getId(), WalletType.MARGIN, "USDC", false));

        UpdateWalletStatusRequest updateReq = new UpdateWalletStatusRequest(WalletStatus.FROZEN);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/id/" + created.getId() + "/status"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(updateReq)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<WalletResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<WalletResponse>>() {});
        assertEquals(WalletStatus.FROZEN, apiResp.getData().getStatus());
    }

    @Test
    @DisplayName("Given user with wallets, When GET /api/v1/wallets/user/{userId} is executed with and without type filter, Then returns filtered list")
    void testGetUserWallets_WithAndWithoutType() throws Exception {
        String token = getAuthToken("filter-wallet@test.com");
        User user = userRepository.findByEmail("filter-wallet@test.com").orElseThrow();

        walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.FUTURES, "BTC", false));
        walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.SPOT, "ETH", false));

        // With type filter
        HttpRequest reqFiltered = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/user/" + user.getId() + "?type=FUTURES"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> respFiltered = httpClient.send(reqFiltered, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respFiltered.statusCode());

        ApiResponse<List<WalletResponse>> apiRespFiltered = objectMapper.readValue(
                respFiltered.body(),
                new TypeReference<ApiResponse<List<WalletResponse>>>() {});
        assertEquals(1, apiRespFiltered.getData().size());
        assertEquals(WalletType.FUTURES, apiRespFiltered.getData().get(0).getWalletType());

        // Without filter
        HttpRequest reqAll = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/user/" + user.getId()))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> respAll = httpClient.send(reqAll, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respAll.statusCode());

        ApiResponse<List<WalletResponse>> apiRespAll = objectMapper.readValue(
                respAll.body(),
                new TypeReference<ApiResponse<List<WalletResponse>>>() {});
        assertEquals(2, apiRespAll.getData().size());
    }

    @Test
    @DisplayName("Given authenticated user with wallet balances, When GET /api/v1/wallets/{userId} is invoked, Then returns HTTP 200 with wallet list")
    void testGetWallets() throws Exception {
        String token = getAuthToken("legacy-wallet@test.com");
        User user = userRepository.findByEmail("legacy-wallet@test.com").orElseThrow();
        walletService.addBalance(user.getId(), "USD", BigDecimal.valueOf(250));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/" + user.getId()))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());
        List<WalletEntity> wallets = objectMapper.readValue(resp.body(), new TypeReference<List<WalletEntity>>() {});
        assertFalse(wallets.isEmpty());
        assertEquals("USD", wallets.get(0).getCurrency());
        assertEquals(0, BigDecimal.valueOf(250).compareTo(wallets.get(0).getBalance()));
    }

    @Test
    @DisplayName("Given request without Bearer token, When accessing /api/v1/wallets/{userId}, Then returns HTTP 403 Forbidden")
    void testGetWallets_Unauthorized() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/1"))
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(403, resp.statusCode());
    }

    @Test
    @DisplayName("Given active wallet with balance, When POST /api/v1/wallets/id/{id}/lock is called, Then returns HTTP 200 with updated locked balance")
    void testLockBalance_Endpoint_Success() throws Exception {
        String token = getAuthToken("lock-test@test.com");
        User user = userRepository.findByEmail("lock-test@test.com").orElseThrow();
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.SPOT, "USDT", true));
        walletService.addBalance(user.getId(), "USDT", BigDecimal.valueOf(100));

        LockBalanceRequest lockReq = new LockBalanceRequest(BigDecimal.valueOf(30), "Order reserve");

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/id/" + wallet.getId() + "/lock"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(lockReq)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<WalletBalanceResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<WalletBalanceResponse>>() {});
        assertTrue(apiResp.isSuccess());
        assertEquals(0, BigDecimal.valueOf(70).compareTo(apiResp.getData().getAvailable()));
        assertEquals(0, BigDecimal.valueOf(30).compareTo(apiResp.getData().getLocked()));
    }

    @Test
    @DisplayName("Given wallet with locked balance, When POST /api/v1/wallets/id/{id}/unlock is called, Then returns HTTP 200 with unlocked balance")
    void testUnlockBalance_Endpoint_Success() throws Exception {
        String token = getAuthToken("unlock-test@test.com");
        User user = userRepository.findByEmail("unlock-test@test.com").orElseThrow();
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.SPOT, "USDT", true));
        walletService.addBalance(user.getId(), "USDT", BigDecimal.valueOf(100));
        walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(30), "Order reserve");

        UnlockBalanceRequest unlockReq = new UnlockBalanceRequest(BigDecimal.valueOf(10), "Partial order cancel");

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/id/" + wallet.getId() + "/unlock"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(unlockReq)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<WalletBalanceResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<WalletBalanceResponse>>() {});
        assertTrue(apiResp.isSuccess());
        assertEquals(0, BigDecimal.valueOf(80).compareTo(apiResp.getData().getAvailable()));
        assertEquals(0, BigDecimal.valueOf(20).compareTo(apiResp.getData().getLocked()));
    }

    @Test
    @DisplayName("Given two wallets, When POST /api/v1/wallets/transfer is called, Then returns HTTP 200 with completed transfer details")
    void testTransfer_Endpoint_Success() throws Exception {
        String token = getAuthToken("transfer-test@test.com");
        User user = userRepository.findByEmail("transfer-test@test.com").orElseThrow();
        WalletResponse w1 = walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.SPOT, "USD", true));
        walletService.addBalance(user.getId(), "USD", BigDecimal.valueOf(200));

        WalletResponse w2 = walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.BOT, "USD", false));

        WalletTransferRequest transferReq = WalletTransferRequest.builder()
                .fromWalletId(w1.getId())
                .toWalletId(w2.getId())
                .amount(BigDecimal.valueOf(80))
                .description("Allocate to trading bot")
                .build();

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/transfer"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(transferReq)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<WalletTransferResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<WalletTransferResponse>>() {});
        assertTrue(apiResp.isSuccess());
        assertNotNull(apiResp.getData().getTransferUuid());
        assertEquals(0, BigDecimal.valueOf(80).compareTo(apiResp.getData().getAmount()));
        assertEquals(w1.getId(), apiResp.getData().getFromWalletId());
        assertEquals(w2.getId(), apiResp.getData().getToWalletId());
    }

    @Test
    @DisplayName("Given wallet with transactions, When GET /api/v1/wallets/id/{id}/transactions is called, Then returns HTTP 200 with transaction history")
    void testGetWalletTransactions_Endpoint_Success() throws Exception {
        String token = getAuthToken("tx-test@test.com");
        User user = userRepository.findByEmail("tx-test@test.com").orElseThrow();
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(user.getId(), WalletType.SPOT, "ETH", true));
        walletService.addBalance(user.getId(), "ETH", BigDecimal.valueOf(5));
        walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(1), "Stake lock");

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/id/" + wallet.getId() + "/transactions"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<List<WalletTransactionResponse>> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<List<WalletTransactionResponse>>>() {});
        assertTrue(apiResp.isSuccess());
        assertFalse(apiResp.getData().isEmpty());
    }

    @Test
    @DisplayName("Given valid GenerateDepositAddressRequest, When POST /api/v1/wallets/addresses/generate, Then returns HTTP 200 with address response")
    void testGenerateDepositAddress_Endpoint_Success() throws Exception {
        String token = getAuthToken("addr-gen-test@test.com");
        User user = userRepository.findByEmail("addr-gen-test@test.com").orElseThrow();

        GenerateDepositAddressRequest reqBody = new GenerateDepositAddressRequest(
                user.getId(), "USDT", "TRC20", "My Tron Vault"
        );

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/addresses/generate"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(reqBody)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<WalletAddressResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<WalletAddressResponse>>() {});
        assertTrue(apiResp.isSuccess());
        assertNotNull(apiResp.getData());
        assertEquals("USDT", apiResp.getData().currency());
        assertEquals("TRC20", apiResp.getData().blockchain());
        assertTrue(apiResp.getData().address().startsWith("T"));
    }

    @Test
    @DisplayName("Given generated addresses, When GET /api/v1/wallets/addresses/{userId}, Then returns list of addresses")
    void testGetDepositAddresses_Endpoint_Success() throws Exception {
        String token = getAuthToken("addr-list-test@test.com");
        User user = userRepository.findByEmail("addr-list-test@test.com").orElseThrow();

        walletService.generateDepositAddress(new GenerateDepositAddressRequest(user.getId(), "USDT", "TRC20", null));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/addresses/" + user.getId() + "?currency=USDT"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<List<WalletAddressResponse>> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<List<WalletAddressResponse>>>() {});
        assertTrue(apiResp.isSuccess());
        assertEquals(1, apiResp.getData().size());
    }

    @Test
    @DisplayName("Given valid DepositFundsRequest, When POST /api/v1/wallets/deposit, Then returns HTTP 200 with credited response")
    void testDepositFunds_Endpoint_Success() throws Exception {
        String token = getAuthToken("deposit-test@test.com");
        User user = userRepository.findByEmail("deposit-test@test.com").orElseThrow();

        DepositFundsRequest reqBody = new DepositFundsRequest(
                user.getId(), "USDT", "TRC20", new BigDecimal("1000.00"), "0xtx_integration_test_123",
                "TExternalSender12345", "TInternalVault12345", "Live trading deposit"
        );

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/deposit"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(reqBody)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<DepositFundsResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<DepositFundsResponse>>() {});
        assertTrue(apiResp.isSuccess());
        assertNotNull(apiResp.getData().depositId());
        assertEquals("USDT", apiResp.getData().currency());
        assertEquals(0, new BigDecimal("1000.00").compareTo(apiResp.getData().amount()));
        assertEquals(0, new BigDecimal("1000.00").compareTo(apiResp.getData().availableBalance()));
    }

    @Test
    @DisplayName("Given user with assets, When GET /api/v1/wallets/user/{userId}/portfolio, Then returns aggregated USD portfolio")
    void testGetPortfolioSummary_Endpoint_Success() throws Exception {
        String token = getAuthToken("portfolio-test@test.com");
        User user = userRepository.findByEmail("portfolio-test@test.com").orElseThrow();

        walletService.depositFunds(new DepositFundsRequest(user.getId(), "USDT", "TRC20", new BigDecimal("2500.00"), null, null, null, null));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/user/" + user.getId() + "/portfolio"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<PortfolioSummaryResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<PortfolioSummaryResponse>>() {});
        assertTrue(apiResp.isSuccess());
        assertEquals(user.getId(), apiResp.getData().userId());
        assertTrue(apiResp.getData().totalEquityUsd().compareTo(BigDecimal.ZERO) > 0);
        assertFalse(apiResp.getData().assets().isEmpty());
    }

    @Test
    @DisplayName("Given user with balance, When POST /api/v1/wallets/withdraw, Then withdraws funds and returns receipt")
    void testWithdrawFunds_Endpoint_Success() throws Exception {
        String token = getAuthToken("withdraw-success@test.com");
        User user = userRepository.findByEmail("withdraw-success@test.com").orElseThrow();

        // Deposit initial balance
        walletService.depositFunds(new DepositFundsRequest(user.getId(), "USDT", "TRC20", new BigDecimal("1000.00"), null, null, null, null));

        String tronDest = "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a";
        WithdrawFundsRequest reqBody = new WithdrawFundsRequest(
                user.getId(), "USDT", "TRC20", new BigDecimal("100.00"), tronDest, "999888", "Terminal withdrawal"
        );

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/withdraw"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(reqBody)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<WithdrawFundsResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<WithdrawFundsResponse>>() {});
        assertTrue(apiResp.isSuccess());
        assertNotNull(apiResp.getData().withdrawalId());
        assertEquals(user.getId(), apiResp.getData().userId());
        assertEquals("USDT", apiResp.getData().currency());
        assertEquals(0, new BigDecimal("100.00").compareTo(apiResp.getData().grossAmount()));
        assertEquals(0, new BigDecimal("1.00").compareTo(apiResp.getData().networkFee()));
        assertEquals(0, new BigDecimal("99.00").compareTo(apiResp.getData().netAmount()));
        assertEquals(tronDest, apiResp.getData().destinationAddress());
        assertEquals(0, new BigDecimal("900.00").compareTo(apiResp.getData().remainingBalance()));
    }

    @Test
    @DisplayName("Given invalid destination address, When POST /api/v1/wallets/withdraw, Then returns 400 Bad Request")
    void testWithdrawFunds_Endpoint_InvalidAddress() throws Exception {
        String token = getAuthToken("withdraw-fail@test.com");
        User user = userRepository.findByEmail("withdraw-fail@test.com").orElseThrow();

        walletService.depositFunds(new DepositFundsRequest(user.getId(), "USDT", "TRC20", new BigDecimal("1000.00"), null, null, null, null));

        WithdrawFundsRequest reqBody = new WithdrawFundsRequest(
                user.getId(), "USDT", "TRC20", new BigDecimal("100.00"), "invalid_address_format", null, null
        );

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/withdraw"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(reqBody)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(400, resp.statusCode());
    }

    @Test
    @DisplayName("Given fee query, When GET /api/v1/wallets/withdraw/fees, Then returns fee schedule")
    void testGetWithdrawalFees_Endpoint_Success() throws Exception {
        String token = getAuthToken("fee-query@test.com");

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/withdraw/fees?currency=USDT"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<List<NetworkFeeDto>> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<ApiResponse<List<NetworkFeeDto>>>() {});
        assertTrue(apiResp.isSuccess());
        assertFalse(apiResp.getData().isEmpty());
        assertTrue(apiResp.getData().stream().allMatch(f -> "USDT".equalsIgnoreCase(f.currency())));
    }
}