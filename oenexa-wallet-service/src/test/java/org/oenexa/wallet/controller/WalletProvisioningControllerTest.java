package org.oenexa.wallet.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.wallet.dto.AuthResponse;
import org.oenexa.wallet.dto.RegisterRequest;
import org.oenexa.wallet.dto.UserWalletProvisionResponse;
import org.oenexa.wallet.dto.UserWalletSummaryDto;
import org.oenexa.wallet.entity.User;
import org.oenexa.wallet.repository.UserRepository;
import org.oenexa.wallet.repository.WalletAddressRepository;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.oenexa.wallet.service.UserWalletProvisioningService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("WalletProvisioningController HTTP Integration Test Suite")
class WalletProvisioningControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletBalanceRepository walletBalanceRepository;

    @Autowired
    private WalletAddressRepository walletAddressRepository;

    private String authToken;
    private User testUser;

    @BeforeEach
    void setUp() throws Exception {
        walletAddressRepository.deleteAll();
        walletBalanceRepository.deleteAll();
        walletRepository.deleteAll();
        userRepository.deleteAll();

        authToken = getAuthToken("user-provision@oenexa.com");
        testUser = userRepository.findByEmail("user-provision@oenexa.com").orElseThrow();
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
    @DisplayName("Should provision 15 multi-coin wallets via POST /api/v1/wallets/provision/{userId}")
    void testProvisionUserWalletsEndpoint() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/provision/" + testUser.getId()))
                .header("Authorization", "Bearer " + authToken)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<UserWalletProvisionResponse> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );

        assertTrue(apiResp.isSuccess());
        assertNotNull(apiResp.getData());
        assertEquals(testUser.getId(), apiResp.getData().userId());
        assertEquals("ACTIVE", apiResp.getData().status());
        assertEquals(UserWalletProvisioningService.SUPPORTED_NETWORKS.size(), apiResp.getData().provisionedAddressesCount());
        assertFalse(apiResp.getData().wallets().isEmpty());
    }

    @Test
    @DisplayName("Should fetch all user addresses via GET /api/v1/wallets/user/{userId}/addresses")
    void testGetUserAddressesEndpoint() throws Exception {
        // First provision
        testProvisionUserWalletsEndpoint();

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/wallets/user/" + testUser.getId() + "/addresses"))
                .header("Authorization", "Bearer " + authToken)
                .GET()
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ApiResponse<List<UserWalletSummaryDto>> apiResp = objectMapper.readValue(
                resp.body(),
                new TypeReference<>() {}
        );

        assertTrue(apiResp.isSuccess());
        assertNotNull(apiResp.getData());
        assertEquals(UserWalletProvisioningService.SUPPORTED_NETWORKS.size(), apiResp.getData().size());
    }
}
