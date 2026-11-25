package org.oenexa.settlement.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.oenexa.settlement.dto.ExchangeObligationDto;
import org.oenexa.settlement.dto.SettleTradeRequest;
import org.oenexa.settlement.dto.SettlementResponseDto;
import org.oenexa.settlement.entity.SettlementStatus;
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
@DisplayName("SettlementController Integration Tests")
class SettlementControllerTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/settlement";
    }

    private String userToken() {
        return "Bearer " + tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(10L)
                        .uuid(UUID.randomUUID().toString())
                        .email("trader@oenexa.com")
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

    @Test
    @DisplayName("Given unauthenticated request, When obligations accessed, Then return 401 Unauthorized")
    void testUnauthenticatedAccess() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/obligations"))
                .GET()
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(401, resp.statusCode());
    }

    @Test
    @DisplayName("Given regular user token, When obligations accessed, Then return 403 Forbidden")
    void testForbiddenForNonAdmin() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/obligations"))
                .header("Authorization", userToken())
                .GET()
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(403, resp.statusCode());
    }

    @Test
    @DisplayName("Given trade settlement request, When submitted over HTTP with auth, Then settle trade")
    void testSettleTradeHttp() throws Exception {
        // Given
        String tradeId = "http-trade-" + UUID.randomUUID();
        String orderId = "http-order-" + UUID.randomUUID();
        String buyerId = "http-user-buyer";
        String sellerId = "http-user-seller";

        SettleTradeRequest request = new SettleTradeRequest(
            tradeId,
            orderId,
            buyerId,
            sellerId,
            "ETH-USDT",
            new BigDecimal("3500.00"),
            new BigDecimal("10.00000000"),
            new BigDecimal("0.0010"),
            new BigDecimal("0.0010"),
            false,
            null
        );

        String json = objectMapper.writeValueAsString(request);
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/trades"))
            .header("Content-Type", "application/json")
            .header("Authorization", userToken())
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();

        // When
        HttpResponse<String> response = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, response.statusCode());
        SettlementResponseDto dto = objectMapper.readValue(response.body(), SettlementResponseDto.class);
        assertEquals(tradeId, dto.tradeId());
        assertEquals("ETH", dto.baseCurrency());
        assertEquals("USDT", dto.quoteCurrency());
        assertEquals(new BigDecimal("35000.00000000"), dto.quoteAmount());
        assertEquals(new BigDecimal("35.00000000"), dto.buyerFee());
        assertEquals(new BigDecimal("35.00000000"), dto.sellerFee());
        assertEquals(new BigDecimal("70.00000000"), dto.totalPlatformRevenue());
        assertEquals(SettlementStatus.SETTLED, dto.status());

        // GET /api/v1/settlement/trades/{tradeId}
        HttpRequest getReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/trades/" + tradeId))
            .header("Authorization", userToken())
            .GET()
            .build();
        HttpResponse<String> getRes = httpClient.send(getReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getRes.statusCode());
        SettlementResponseDto queried = objectMapper.readValue(getRes.body(), SettlementResponseDto.class);
        assertEquals(tradeId, queried.tradeId());

        // GET /api/v1/settlement/user/{userId}
        HttpRequest userReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/user/" + buyerId))
            .header("Authorization", userToken())
            .GET()
            .build();
        HttpResponse<String> userRes = httpClient.send(userReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, userRes.statusCode());
        List<SettlementResponseDto> userSettlements = objectMapper.readValue(
            userRes.body(),
            new TypeReference<List<SettlementResponseDto>>() {}
        );
        assertFalse(userSettlements.isEmpty());
        assertTrue(userSettlements.stream().anyMatch(s -> s.tradeId().equals(tradeId)));
    }

    @Test
    @DisplayName("Given obligations endpoint, When queried by admin, Then return and reconcile over HTTP")
    void testObligationsAndReconcileHttp() throws Exception {
        // Given
        String exchangeId = "kraken";
        String tradeId = "http-ext-" + UUID.randomUUID();

        SettleTradeRequest request = new SettleTradeRequest(
            tradeId,
            "order-kraken-1",
            "user-1",
            "ext-kraken",
            "SOL-USDT",
            new BigDecimal("150.00"),
            new BigDecimal("20.00000000"),
            new BigDecimal("0.0010"),
            new BigDecimal("0.0010"),
            true,
            exchangeId
        );

        String json = objectMapper.writeValueAsString(request);
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/trades"))
            .header("Content-Type", "application/json")
            .header("Authorization", userToken())
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode());

        // When GET obligations with admin token
        HttpRequest obReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/obligations"))
            .header("Authorization", adminToken())
            .GET()
            .build();
        HttpResponse<String> obRes = httpClient.send(obReq, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, obRes.statusCode());
        List<ExchangeObligationDto> obligations = objectMapper.readValue(
            obRes.body(),
            new TypeReference<List<ExchangeObligationDto>>() {}
        );
        assertTrue(obligations.stream().anyMatch(o -> o.exchangeId().equals(exchangeId)));

        // When POST reconcile with admin token
        HttpRequest recReq = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/obligations/reconcile?exchangeId=" + exchangeId + "&currency=USDT&clearAmount=1000.00"))
            .header("Authorization", adminToken())
            .POST(HttpRequest.BodyPublishers.noBody())
            .build();
        HttpResponse<String> recRes = httpClient.send(recReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, recRes.statusCode());
        ExchangeObligationDto recDto = objectMapper.readValue(recRes.body(), ExchangeObligationDto.class);
        assertEquals(exchangeId, recDto.exchangeId());
        assertEquals(new BigDecimal("2000.00000000"), recDto.netObligationAmount());
    }
}
