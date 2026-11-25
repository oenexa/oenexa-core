package org.oenexa.portfolio.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.portfolio.dto.*;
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

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("PortfolioController Integration Tests")
class PortfolioControllerTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/portfolio";
    }

    private String userToken() {
        return "Bearer " + tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(10L)
                        .uuid(UUID.randomUUID().toString())
                        .email("portfolio-user@oenexa.com")
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
    }

    @Test
    @DisplayName("Given unauthenticated request, When portfolio accessed, Then return 401 Unauthorized")
    void testUnauthenticatedAccess() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/summary/user-unauth"))
                .GET()
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(401, resp.statusCode());
    }

    @Test
    @DisplayName("Record trade and fetch summary, positions, performance via HTTP with auth")
    void testPortfolioEndpointsHttp() throws Exception {
        String userId = "http-user-" + UUID.randomUUID();

        // 1. POST /api/v1/portfolio/trades/record (BUY 2 SOL @ $150)
        RecordTradeLotRequest buyReq = new RecordTradeLotRequest(
            userId,
            "SOL",
            "BUY",
            new BigDecimal("2.0"),
            new BigDecimal("150.00")
        );

        String json = objectMapper.writeValueAsString(buyReq);
        HttpRequest postReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/trades/record"))
            .header("Content-Type", "application/json")
            .header("Authorization", userToken())
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();

        HttpResponse<String> postRes = httpClient.send(postReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, postRes.statusCode());

        PositionDto posDto = objectMapper.readValue(postRes.body(), PositionDto.class);
        assertEquals("SOL", posDto.symbol());
        assertEquals(new BigDecimal("2.00000000"), posDto.totalQuantity());
        assertEquals(new BigDecimal("300.00000000"), posDto.totalCostBasisUsd());

        // 2. GET /api/v1/portfolio/positions/{userId}/{symbol}
        HttpRequest getPosReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/positions/" + userId + "/SOL"))
            .header("Authorization", userToken())
            .GET()
            .build();
        HttpResponse<String> getPosRes = httpClient.send(getPosReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getPosRes.statusCode());
        PositionDto singlePos = objectMapper.readValue(getPosRes.body(), PositionDto.class);
        assertEquals("SOL", singlePos.symbol());

        // 3. GET /api/v1/portfolio/positions/{userId}
        HttpRequest getAllPosReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/positions/" + userId))
            .header("Authorization", userToken())
            .GET()
            .build();
        HttpResponse<String> getAllPosRes = httpClient.send(getAllPosReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getAllPosRes.statusCode());
        List<PositionDto> posList = objectMapper.readValue(
            getAllPosRes.body(),
            new TypeReference<List<PositionDto>>() {}
        );
        assertEquals(1, posList.size());

        // 4. GET /api/v1/portfolio/summary/{userId}
        HttpRequest getSumReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/summary/" + userId))
            .header("Authorization", userToken())
            .GET()
            .build();
        HttpResponse<String> getSumRes = httpClient.send(getSumReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getSumRes.statusCode());
        PortfolioSummaryDto summary = objectMapper.readValue(getSumRes.body(), PortfolioSummaryDto.class);
        assertEquals(userId, summary.userId());
        assertEquals(new BigDecimal("360.00"), summary.totalPortfolioValueUsd());

        // 5. GET /api/v1/portfolio/performance/{userId}
        HttpRequest getPerfReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/performance/" + userId))
            .header("Authorization", userToken())
            .GET()
            .build();
        HttpResponse<String> getPerfRes = httpClient.send(getPerfReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getPerfRes.statusCode());
        PortfolioPerformanceDto perf = objectMapper.readValue(getPerfRes.body(), PortfolioPerformanceDto.class);
        assertEquals(userId, perf.userId());
        assertNotNull(perf.totalProfitLossUsd());
    }
}
