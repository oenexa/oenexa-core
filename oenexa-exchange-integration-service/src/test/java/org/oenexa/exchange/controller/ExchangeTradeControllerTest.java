package org.oenexa.exchange.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.dto.*;
import org.oenexa.exchange.entity.*;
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
@DisplayName("ExchangeTradeController Integration Tests")
class ExchangeTradeControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/exchanges";
    }

    @Test
    @DisplayName("POST /api/v1/exchanges/{exchangeId}/orders places and executes order")
    void testPlaceOrderHttp() throws Exception {
        ExchangeOrderRequestDto reqPayload = new ExchangeOrderRequestDto(
            "HTTP-ORD-101",
            "BTC-USDT",
            OrderSide.BUY,
            OrderType.LIMIT,
            new BigDecimal("68450.00"),
            new BigDecimal("1.5")
        );

        String json = objectMapper.writeValueAsString(reqPayload);
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/BINANCE/orders"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ExchangeOrderResponseDto order = objectMapper.readValue(resp.body(), ExchangeOrderResponseDto.class);
        assertEquals("HTTP-ORD-101", order.clientOrderId());
        assertEquals(ExchangeId.BINANCE, order.exchangeId());
        assertEquals(ExchangeOrderStatus.FILLED, order.status());
        assertEquals(0, order.executedQuantity().compareTo(new BigDecimal("1.5")));
    }

    @Test
    @DisplayName("DELETE /api/v1/exchanges/{exchangeId}/orders/{orderId} cancels order")
    void testCancelOrderHttp() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/KRAKEN/orders/EXCH-ORD-777?symbol=BTC-USDT"))
            .DELETE()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ExchangeOrderResponseDto order = objectMapper.readValue(resp.body(), ExchangeOrderResponseDto.class);
        assertEquals(ExchangeId.KRAKEN, order.exchangeId());
        assertEquals(ExchangeOrderStatus.CANCELLED, order.status());
    }

    @Test
    @DisplayName("GET /api/v1/exchanges/{exchangeId}/balances returns multi-coin balances")
    void testGetBalancesHttp() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/OKX/balances"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        List<ExchangeBalanceDto> balances = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertFalse(balances.isEmpty());
        assertEquals(ExchangeId.OKX, balances.get(0).exchangeId());
        assertEquals("USDT", balances.get(0).asset());
    }
}
