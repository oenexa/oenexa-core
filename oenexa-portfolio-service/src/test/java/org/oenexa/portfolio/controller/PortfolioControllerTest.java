package org.oenexa.portfolio.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.portfolio.dto.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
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

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/portfolio";
    }

    @Test
    @DisplayName("Record trade and fetch summary, positions, performance via HTTP")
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
            .GET()
            .build();
        HttpResponse<String> getPosRes = httpClient.send(getPosReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getPosRes.statusCode());
        PositionDto singlePos = objectMapper.readValue(getPosRes.body(), PositionDto.class);
        assertEquals("SOL", singlePos.symbol());

        // 3. GET /api/v1/portfolio/positions/{userId}
        HttpRequest getAllPosReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/positions/" + userId))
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
            .GET()
            .build();
        HttpResponse<String> getSumRes = httpClient.send(getSumReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getSumRes.statusCode());
        PortfolioSummaryDto summary = objectMapper.readValue(getSumRes.body(), PortfolioSummaryDto.class);
        assertEquals(userId, summary.userId());
        // SOL mkt price = 180, 2 SOL = 360
        assertEquals(new BigDecimal("360.00"), summary.totalPortfolioValueUsd());

        // 5. GET /api/v1/portfolio/performance/{userId}
        HttpRequest getPerfReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/performance/" + userId))
            .GET()
            .build();
        HttpResponse<String> getPerfRes = httpClient.send(getPerfReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getPerfRes.statusCode());
        PortfolioPerformanceDto perf = objectMapper.readValue(getPerfRes.body(), PortfolioPerformanceDto.class);
        assertEquals("SOL", perf.bestPerformingAsset());
    }
}
