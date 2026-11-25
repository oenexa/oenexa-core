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
@DisplayName("OmsOrderController Integration Tests")
class OmsOrderControllerTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/orders";
    }

    private String authHeader() {
        String token = tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(1L)
                        .uuid(UUID.randomUUID().toString())
                        .email("trader@oenexa.com")
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
        return "Bearer " + token;
    }

    @Test
    @DisplayName("Given unauthenticated request, When orders accessed, Then return 401 Unauthorized")
    void testUnauthenticatedAccess() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/user/user-123"))
                .GET()
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(401, resp.statusCode());
    }

    @Test
    @DisplayName("Given create order request, When posted with valid auth, Then order is created and executed")
    void testCreateOrderHttp() throws Exception {
        // Given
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
            .header("Authorization", authHeader())
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, resp.statusCode());
        OrderResponseDto order = objectMapper.readValue(resp.body(), OrderResponseDto.class);
        assertEquals("HTTP-ORD-BTC-001", order.clientOrderId());
        assertEquals("user-8888", order.userId());
        assertEquals(OmsOrderStatus.FILLED, order.status());
        assertEquals(0, order.executedQuantity().compareTo(new BigDecimal("1.0")));
    }

    @Test
    @DisplayName("Given existing order, When query by client order id, Then return matched order")
    void testGetOrderByClientIdHttp() throws Exception {
        // Given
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
            .header("Authorization", authHeader())
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();
        httpClient.send(createReq, HttpResponse.BodyHandlers.ofString());

        HttpRequest getReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/client/HTTP-QUERY-001"))
            .header("Authorization", authHeader())
            .GET()
            .build();

        // When
        HttpResponse<String> resp = httpClient.send(getReq, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, resp.statusCode());
        OrderResponseDto order = objectMapper.readValue(resp.body(), OrderResponseDto.class);
        assertEquals("HTTP-QUERY-001", order.clientOrderId());
        assertEquals("user-9999", order.userId());
    }

    @Test
    @DisplayName("Given user with orders, When query by user id, Then return order list")
    void testGetOrdersByUserHttp() throws Exception {
        // Given
        HttpRequest getReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/user/user-8888"))
            .header("Authorization", authHeader())
            .GET()
            .build();

        // When
        HttpResponse<String> resp = httpClient.send(getReq, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, resp.statusCode());
        List<OrderResponseDto> list = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertFalse(list.isEmpty());
        assertEquals("user-8888", list.get(0).userId());
    }

    @Test
    @DisplayName("Given active order, When cancelled by owner, Then order is cancelled")
    void testCancelOrderHttp() throws Exception {
        // Given
        CreateOrderRequest request = new CreateOrderRequest(
            "HTTP-CANCEL-001",
            "user-cancel",
            "BTC-USDT",
            OrderSide.BUY,
            OrderType.STOP_LOSS,
            new BigDecimal("50000.00"),
            new BigDecimal("49500.00"),
            new BigDecimal("0.5"),
            null
        );
        String json = objectMapper.writeValueAsString(request);
        HttpRequest createReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl()))
            .header("Content-Type", "application/json")
            .header("Authorization", authHeader())
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();
        HttpResponse<String> createResp = httpClient.send(createReq, HttpResponse.BodyHandlers.ofString());
        OrderResponseDto created = objectMapper.readValue(createResp.body(), OrderResponseDto.class);

        HttpRequest cancelReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/" + created.orderId() + "?userId=user-cancel"))
            .header("Authorization", authHeader())
            .DELETE()
            .build();

        // When
        HttpResponse<String> cancelResp = httpClient.send(cancelReq, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, cancelResp.statusCode());
        CancelOrderResponse cancelDto = objectMapper.readValue(cancelResp.body(), CancelOrderResponse.class);
        assertEquals(created.orderId(), cancelDto.orderId());
        assertEquals(OmsOrderStatus.CANCELLED, cancelDto.status());
    }
}
