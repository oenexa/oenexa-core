package org.oenexa.oms.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.oms.dto.CancelOrderResponse;
import org.oenexa.oms.dto.CreateOrderRequest;
import org.oenexa.oms.dto.OrderResponseDto;
import org.oenexa.oms.entity.OmsOrderStatus;
import org.oenexa.oms.entity.OrderSide;
import org.oenexa.oms.entity.OrderType;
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
@DisplayName("OmsOrderController Integration Tests")
class OmsOrderControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/orders";
    }

    @Test
    @DisplayName("POST /api/v1/orders creates and executes order via HTTP")
    void testCreateOrderHttp() throws Exception {
        CreateOrderRequest request = new CreateOrderRequest(
            "HTTP-ORD-BTC-001",
            "user-8888",
            "BTC-USDT",
            OrderSide.BUY,
            OrderType.MARKET,
            null,
            null,
            new BigDecimal("1.0"),
            null
        );

        String json = objectMapper.writeValueAsString(request);
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl()))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        OrderResponseDto order = objectMapper.readValue(resp.body(), OrderResponseDto.class);
        assertEquals("HTTP-ORD-BTC-001", order.clientOrderId());
        assertEquals("user-8888", order.userId());
        assertEquals(OmsOrderStatus.FILLED, order.status());
        assertEquals(0, order.executedQuantity().compareTo(new BigDecimal("1.0")));
    }

    @Test
    @DisplayName("GET /api/v1/orders/client/{clientOrderId} returns order by client ID")
    void testGetOrderByClientIdHttp() throws Exception {
        CreateOrderRequest request = new CreateOrderRequest(
            "HTTP-QUERY-001",
            "user-9999",
            "ETH-USDT",
            OrderSide.SELL,
            OrderType.LIMIT,
            new BigDecimal("3550.00"),
            null,
            new BigDecimal("2.0"),
            null
        );

        String json = objectMapper.writeValueAsString(request);
        HttpRequest createReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl()))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();
        httpClient.send(createReq, HttpResponse.BodyHandlers.ofString());

        HttpRequest getReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/client/HTTP-QUERY-001"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(getReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        OrderResponseDto order = objectMapper.readValue(resp.body(), OrderResponseDto.class);
        assertEquals("HTTP-QUERY-001", order.clientOrderId());
        assertEquals("user-9999", order.userId());
    }

    @Test
    @DisplayName("GET /api/v1/orders/user/{userId} returns orders for user")
    void testGetOrdersByUserHttp() throws Exception {
        HttpRequest getReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/user/user-8888"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(getReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        List<OrderResponseDto> list = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertFalse(list.isEmpty());
        assertEquals("user-8888", list.get(0).userId());
    }
}
