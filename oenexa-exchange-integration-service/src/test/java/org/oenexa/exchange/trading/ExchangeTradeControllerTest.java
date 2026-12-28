package org.oenexa.exchange.trading;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.common.model.OrderSide;
import org.oenexa.exchange.common.model.OrderType;
import org.oenexa.exchange.trading.dto.ExchangeBalanceDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.trading.entity.ExchangeOrderStatus;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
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
@DisplayName("ExchangeTradeController Integration Tests")
class ExchangeTradeControllerTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/exchanges";
    }

    private String authHeader() {
        String token = tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(101L)
                        .uuid(UUID.randomUUID().toString())
                        .email("trader@oenexa.com")
                        .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
        return "Bearer " + token;
    }

    @Test
    @DisplayName("Given order request, When posted with valid auth, Then order is placed and filled")
    void testPlaceOrderHttp() throws Exception {
        // Given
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
            .header("Authorization", authHeader())
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, resp.statusCode());
        ExchangeOrderResponseDto order = objectMapper.readValue(resp.body(), ExchangeOrderResponseDto.class);
        assertEquals("HTTP-ORD-101", order.clientOrderId());
        assertEquals(ExchangeId.BINANCE, order.exchangeId());
        assertEquals(ExchangeOrderStatus.FILLED, order.status());
        assertEquals(0, order.executedQuantity().compareTo(new BigDecimal("1.5")));
    }

    @Test
    @DisplayName("Given active order, When cancel requested with valid auth, Then order is cancelled")
    void testCancelOrderHttp() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/KRAKEN/orders/EXCH-ORD-777?symbol=BTC-USDT"))
            .header("Authorization", authHeader())
            .DELETE()
            .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, resp.statusCode());
        ExchangeOrderResponseDto order = objectMapper.readValue(resp.body(), ExchangeOrderResponseDto.class);
        assertEquals(ExchangeId.KRAKEN, order.exchangeId());
        assertEquals(ExchangeOrderStatus.CANCELLED, order.status());
    }

    @Test
    @DisplayName("Given exchange account, When balances queried with valid auth, Then multi-coin balances returned")
    void testGetBalancesHttp() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/OKX/balances"))
            .header("Authorization", authHeader())
            .GET()
            .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, resp.statusCode());
        List<ExchangeBalanceDto> balances = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertFalse(balances.isEmpty());
        assertEquals(ExchangeId.OKX, balances.get(0).exchangeId());
        assertEquals("USDT", balances.get(0).asset());
    }
}
