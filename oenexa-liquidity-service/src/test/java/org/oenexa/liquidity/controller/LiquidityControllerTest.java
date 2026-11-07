package org.oenexa.liquidity.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.liquidity.dto.*;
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
@DisplayName("LiquidityController Integration Tests")
class LiquidityControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/liquidity";
    }

    @Test
    @DisplayName("GET /api/v1/liquidity/venues returns all 7 liquidity venues")
    void testGetVenuesHttp() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/venues"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        List<LiquidityVenueDto> venues = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertEquals(7, venues.size());
        assertTrue(venues.stream().anyMatch(v -> v.exchangeId().equals("BINANCE")));
        assertTrue(venues.stream().anyMatch(v -> v.exchangeId().equals("COINBASE")));
    }

    @Test
    @DisplayName("GET /api/v1/liquidity/depth/consolidated/{symbol} returns merged virtual orderbook")
    void testGetConsolidatedDepthHttp() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/depth/consolidated/BTC-USDT?depth=15"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ConsolidatedOrderBookDto cob = objectMapper.readValue(resp.body(), ConsolidatedOrderBookDto.class);
        assertEquals("BTC-USDT", cob.symbol());
        assertEquals(15, cob.bids().size());
        assertEquals(15, cob.asks().size());
        assertNotNull(cob.bids().get(0).venue());
    }

    @Test
    @DisplayName("POST /api/v1/liquidity/route/estimate returns optimal multi-exchange route")
    void testEstimateRouteHttp() throws Exception {
        RouteEstimateRequest request = new RouteEstimateRequest(
            "BTC-USDT",
            "BUY",
            new BigDecimal("2.5")
        );

        String json = objectMapper.writeValueAsString(request);
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/route/estimate"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        RouteEstimateResponse route = objectMapper.readValue(resp.body(), RouteEstimateResponse.class);
        assertEquals("BTC-USDT", route.symbol());
        assertEquals(0, route.requestedQuantity().compareTo(new BigDecimal("2.5")));
        assertTrue(route.slices().size() >= 2);
        assertNotNull(route.estimatedVwap());
    }

    @Test
    @DisplayName("POST /api/v1/liquidity/route/execute executes multi-exchange sliced order")
    void testExecuteRouteHttp() throws Exception {
        ExecuteRouteRequest request = new ExecuteRouteRequest(
            null,
            "CLI-EXEC-HTTP-001",
            "SOL-USDT",
            "BUY",
            new BigDecimal("10.0")
        );

        String json = objectMapper.writeValueAsString(request);
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/route/execute"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        LiquidityExecutionResult result = objectMapper.readValue(resp.body(), LiquidityExecutionResult.class);
        assertEquals("CLI-EXEC-HTTP-001", result.clientOrderId());
        assertEquals("COMPLETED", result.status());
        assertEquals(0, result.totalExecutedQty().compareTo(new BigDecimal("10.0")));
        assertTrue(result.childOrders().size() >= 2);
    }
}
