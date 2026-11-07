package org.oenexa.monitoring.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.monitoring.dto.MonitoredChainResponse;
import org.oenexa.monitoring.dto.RegisterMonitoredAddressRequest;
import org.oenexa.monitoring.entity.MonitoredAddressEntity;
import org.oenexa.monitoring.repository.MonitoredAddressRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("MonitoringController Integration Tests")
class MonitoringControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired
    private MonitoredAddressRepository addressRepository;

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/monitoring";
    }

    @BeforeEach
    void setUp() {
        addressRepository.deleteAll();
    }

    @Test
    @DisplayName("GET /api/v1/monitoring/chains - list all supported blockchain nodes")
    void testGetChains() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/chains"))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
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
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/chains/BITCOIN"))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());

        MonitoredChainResponse chain = objectMapper.readValue(response.body(), MonitoredChainResponse.class);
        assertEquals("BITCOIN", chain.getBlockchain());
        assertEquals(2, chain.getConfirmationThreshold());
        assertTrue(chain.getIsActive());
    }

    @Test
    @DisplayName("POST /api/v1/monitoring/addresses - register address for monitoring")
    void testRegisterAddress() throws Exception {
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
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());

        // Verify lookup via GET /api/v1/monitoring/addresses/user/100001
        HttpRequest getReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/addresses/user/100001"))
                .GET()
                .build();

        HttpResponse<String> getRes = httpClient.send(getReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getRes.statusCode());

        List<MonitoredAddressEntity> addrs = objectMapper.readValue(
                getRes.body(), new TypeReference<List<MonitoredAddressEntity>>() {});
        assertEquals(1, addrs.size());
        assertEquals("TTestAddressForTronDeposit123456", addrs.get(0).getAddress());
    }
}
