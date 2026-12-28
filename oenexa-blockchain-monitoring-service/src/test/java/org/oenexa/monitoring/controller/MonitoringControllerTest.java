package org.oenexa.monitoring.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.monitoring.dto.MonitoredChainResponse;
import org.oenexa.monitoring.dto.RegisterMonitoredAddressRequest;
import org.oenexa.monitoring.repository.MonitoredAddressRepository;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("MonitoringController Integration Tests")
class MonitoringControllerTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired
    private MonitoredAddressRepository addressRepository;

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/monitoring";
    }

    private String userToken() {
        return "Bearer " + tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(10L)
                        .uuid(UUID.randomUUID().toString())
                        .email("user@oenexa.com")
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
    }

    private String adminToken() {
        return "Bearer " + tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(1L)
                        .uuid(UUID.randomUUID().toString())
                        .email("admin@oenexa.com")
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
    }

    @BeforeEach
    void setUp() {
        addressRepository.deleteAll();
    }

    @Test
    @DisplayName("Given unauthenticated scan trigger, When invoked, Then return 401 Unauthorized")
    void testUnauthenticatedScanAll() throws Exception {
        // Given
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/scan-all"))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        // When
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(401, response.statusCode());
    }

    @Test
    @DisplayName("Given user token, When address registration invoked, Then return 403 Forbidden")
    void testForbiddenForNonAdmin() throws Exception {
        // Given
        RegisterMonitoredAddressRequest req = RegisterMonitoredAddressRequest.builder()
                .userId(100001L)
                .walletId(5L)
                .blockchain("TRON")
                .currency("USDT")
                .address("TTestAddressForTronDeposit123456")
                .build();
        String body = objectMapper.writeValueAsString(req);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/addresses"))
                .header("Content-Type", "application/json")
                .header("Authorization", userToken())
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        // When
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(403, response.statusCode());
    }

    @Test
    @DisplayName("GET /api/v1/monitoring/chains - list all supported blockchain nodes")
    void testGetChains() throws Exception {
        // Given
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/chains"))
                .GET()
                .build();

        // When
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, response.statusCode());
        List<MonitoredChainResponse> chains = objectMapper.readValue(
                response.body(), new TypeReference<List<MonitoredChainResponse>>() {});

        assertFalse(chains.isEmpty());
        assertTrue(chains.stream().anyMatch(c -> "BITCOIN".equals(c.getBlockchain())));
        assertTrue(chains.stream().anyMatch(c -> "ETHEREUM".equals(c.getBlockchain())));
        assertTrue(chains.stream().anyMatch(c -> "TRON".equals(c.getBlockchain())));
        assertTrue(chains.stream().anyMatch(c -> "SOLANA".equals(c.getBlockchain())));
    }

    @Test
    @DisplayName("GET /api/v1/monitoring/chains/BITCOIN - get specific chain info")
    void testGetSpecificChain() throws Exception {
        // Given
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/chains/BITCOIN"))
                .GET()
                .build();

        // When
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, response.statusCode());
        MonitoredChainResponse chain = objectMapper.readValue(response.body(), MonitoredChainResponse.class);
        assertEquals("BITCOIN", chain.getBlockchain());
        assertEquals(2, chain.getConfirmationThreshold());
        assertTrue(chain.getIsActive());
    }

    @Test
    @DisplayName("POST /api/v1/monitoring/addresses - register address for monitoring with admin auth")
    void testRegisterAddress() throws Exception {
        // Given
        RegisterMonitoredAddressRequest req = RegisterMonitoredAddressRequest.builder()
                .userId(100001L)
                .walletId(5L)
                .blockchain("TRON")
                .currency("USDT")
                .address("TTestAddressForTronDeposit123456")
                .build();

        String body = objectMapper.writeValueAsString(req);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/addresses"))
                .header("Content-Type", "application/json")
                .header("Authorization", adminToken())
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        // When
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, response.statusCode());
        assertTrue(addressRepository.findByBlockchainIgnoreCaseAndAddressIgnoreCase("TRON", "TTestAddressForTronDeposit123456").isPresent());

        // GET /api/v1/monitoring/addresses/user/100001
        HttpResponse<String> userAddrsRes = httpClient.send(HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/addresses/user/100001"))
                .header("Authorization", userToken()).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, userAddrsRes.statusCode());

        // POST /api/v1/monitoring/chains/BITCOIN/scan/840005
        HttpResponse<String> scanBlockRes = httpClient.send(HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/chains/BITCOIN/scan/840005"))
                .header("Authorization", adminToken()).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, scanBlockRes.statusCode());

        // POST /api/v1/monitoring/scan-all
        HttpResponse<String> scanAllRes = httpClient.send(HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/scan-all"))
                .header("Authorization", adminToken()).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, scanAllRes.statusCode());

        // POST /api/v1/monitoring/check-confirmations
        HttpResponse<String> checkConfsRes = httpClient.send(HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/check-confirmations"))
                .header("Authorization", adminToken()).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, checkConfsRes.statusCode());
    }
}
