package org.oenexa.marketdata.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.marketdata.model.OrderBookSnapshot;
import org.oenexa.marketdata.model.Ticker;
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
@DisplayName("MarketData Security and Resilience Test Suite")
class MarketDataSecurityAndEdgeTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider marketDataJwtTokenProvider;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    @DisplayName("Given unauthenticated POST request to market data service, When sent without token, Then return 401")
    void testUnauthorizedWriteBlocked() throws Exception {
        // Given
        HttpRequest unauthPost = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/market/ticker"))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(unauthPost, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(401, resp.statusCode());
        assertTrue(resp.body().contains("Unauthorized"));
    }

    @Test
    @DisplayName("Given symbol variations and null edge inputs, When normalizing and updating market state, Then handle deterministically")
    void testGeneratorAndServiceEdgeCases() {
        // Given
        MarketDataServiceImpl service = new MarketDataServiceImpl();

        // When & Then
        assertEquals("BTC-USDT", SyntheticMarketDataGenerator.normalizeSymbol(null));
        assertEquals("ETH-USDT", SyntheticMarketDataGenerator.normalizeSymbol("ethusdt"));
        assertEquals("SOL-USDT", SyntheticMarketDataGenerator.normalizeSymbol("sol/usdt"));

        Ticker unknown = service.getTicker("NEWCOIN-USDT");
        assertEquals(0, unknown.getPrice().compareTo(new BigDecimal("100.00")));

        OrderBookSnapshot ob = service.getOrderBook("NEWCOIN-USDT", 5);
        assertEquals(5, ob.getBids().size());

        service.updateTicker(null);
        service.updateOrderBook(null);
        assertNotNull(marketDataJwtTokenProvider);
    }
}
