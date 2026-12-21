package org.oenexa.wallet.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.User;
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
@DisplayName("Wallet Crypto Addresses, Deposits, Portfolio & Withdrawals HTTP BDD Test Suite")
class WalletCryptoControllerTest {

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
    @DisplayName("Given deposit address and deposit endpoints, When invoked, Then return generated addresses, credited deposit, and portfolio")
    void testAddressDepositAndPortfolioEndpoints() throws Exception {
        String token = getAuthToken("crypto-ctrl@test.com");
        User user = userRepository.findByEmail("crypto-ctrl@test.com").orElseThrow();

        HttpResponse<String> addrResp = post("/api/v1/wallets/addresses/generate",
                new GenerateDepositAddressRequest(user.getId(), "USDT", "TRC20", "My Tron Vault"), token);
        assertEquals(200, addrResp.statusCode());

        HttpResponse<String> listAddr = get("/api/v1/wallets/addresses/" + user.getId() + "?currency=USDT", token);
        assertEquals(200, listAddr.statusCode());
        ApiResponse<List<WalletAddressResponse>> addrList = objectMapper.readValue(listAddr.body(), new TypeReference<>() {});
        assertEquals(1, addrList.getData().size());

        HttpResponse<String> depResp = post("/api/v1/wallets/deposit",
                new DepositFundsRequest(user.getId(), "USDT", "TRC20", new BigDecimal("1000.00"), "0xtx_ctrl_123", "TExt", "TInt", "Dep"), token);
        assertEquals(200, depResp.statusCode());

        HttpResponse<String> portResp = get("/api/v1/wallets/user/" + user.getId() + "/portfolio", token);
        assertEquals(200, portResp.statusCode());
        ApiResponse<PortfolioSummaryResponse> summary = objectMapper.readValue(portResp.body(), new TypeReference<>() {});
        assertTrue(summary.getData().totalEquityUsd().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("Given an unverified ONXC wallet address, When native wallet endpoints are called, Then each request receives a fail-closed client error")
    void rejectsUnverifiedNativeOnxcWalletEndpoints() throws Exception {
        // Given
        String token = getAuthToken("pqc-native-ctrl@test.com");
        User user = userRepository.findByEmail("pqc-native-ctrl@test.com").orElseThrow();
        String nativeAddress = "0x" + "a".repeat(64);

        // When
        HttpResponse<String> generatedAddress = post("/api/v1/wallets/addresses/generate",
                new GenerateDepositAddressRequest(user.getId(), "ONXC", "OENEXA", null), token);
        HttpResponse<String> depositedFunds = post("/api/v1/wallets/deposit",
                new DepositFundsRequest(user.getId(), "ONXC", "OENEXA", BigDecimal.ONE,
                        "0xpqc-deposit", "external", nativeAddress, null), token);
        HttpResponse<String> withdrawnFunds = post("/api/v1/wallets/withdraw",
                new WithdrawFundsRequest(user.getId(), "ONXC", "OENEXA", BigDecimal.ONE,
                        nativeAddress, null, null), token);

        // Then
        assertEquals(400, generatedAddress.statusCode());
        assertEquals(400, depositedFunds.statusCode());
        assertEquals(400, withdrawnFunds.statusCode());
    }

    @Test
    @DisplayName("Given withdrawal valid/invalid requests and fee query, When endpoints invoked, Then enforce validations and return fee schedule")
    void testWithdrawAndFeesEndpoints() throws Exception {
        String token = getAuthToken("withdraw-ctrl@test.com");
        User user = userRepository.findByEmail("withdraw-ctrl@test.com").orElseThrow();
        walletService.depositFunds(new DepositFundsRequest(user.getId(), "USDT", "TRC20", new BigDecimal("1000.00"), null, null, null, null));

        String tronDest = "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a";
        HttpResponse<String> ok = post("/api/v1/wallets/withdraw",
                new WithdrawFundsRequest(user.getId(), "USDT", "TRC20", new BigDecimal("100.00"), tronDest, "999888", "Wth"), token);
        assertEquals(200, ok.statusCode());
        ApiResponse<WithdrawFundsResponse> okBody = objectMapper.readValue(ok.body(), new TypeReference<>() {});
        assertEquals(0, new BigDecimal("99.00").compareTo(okBody.getData().netAmount()));

        HttpResponse<String> badAddr = post("/api/v1/wallets/withdraw",
                new WithdrawFundsRequest(user.getId(), "USDT", "TRC20", new BigDecimal("100.00"), "invalid_addr", null, null), token);
        assertEquals(400, badAddr.statusCode());

        HttpResponse<String> fees = get("/api/v1/wallets/withdraw/fees?currency=USDT", token);
        assertEquals(200, fees.statusCode());
        ApiResponse<List<NetworkFeeDto>> feeList = objectMapper.readValue(fees.body(), new TypeReference<>() {});
        assertFalse(feeList.getData().isEmpty());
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
