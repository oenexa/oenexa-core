package org.oenexa.risk.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.risk.dto.TransactionRiskRequest;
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

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("RiskSecurityIntegrationTest - Stateless Authentication")
class RiskSecurityIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/risk";
    }

    private String userToken() {
        return "Bearer " + tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(101L)
                        .uuid(UUID.randomUUID().toString())
                        .email("risk-analyst@oenexa.com")
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
    }

    @Test
    @DisplayName("Given unauthenticated request, When risk evaluation requested, Then return 401 Unauthorized")
    void testUnauthenticatedRiskCall() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/metrics"))
                .GET()
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(401, resp.statusCode());
    }

    @Test
    @DisplayName("Given authenticated request, When risk metrics requested, Then return 200 OK")
    void testAuthenticatedMetricsCall() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/metrics"))
                .header("Authorization", userToken())
                .GET()
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, resp.statusCode());
    }

    @Test
    @DisplayName("Given authenticated transaction risk request, When posted, Then return 200 OK")
    void testAuthenticatedTransactionRiskCall() throws Exception {
        // Given
        TransactionRiskRequest request = TransactionRiskRequest.builder()
                .userId(1L)
                .amount(new BigDecimal("500.00"))
                .currency("USDT")
                .velocityPerHour(3)
                .isNewRecipient(false)
                .build();

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/transaction"))
                .header("Content-Type", "application/json")
                .header("Authorization", userToken())
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(request)))
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, resp.statusCode());
    }
}
