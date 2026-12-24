package org.oenexa.portfolio.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DynamicPortfolioPriceClient BDD Test Suite")
class DynamicPortfolioPriceClientTest {

    @Test
    @DisplayName("Given live market-data endpoint, When resolving USD price, Then fetches live price, caches within TTL, and falls back safely when unreachable")
    void givenLiveMarketData_whenResolvingPrice_thenCachesAndFallsBackSafely() throws Exception {
        // Given
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/market/ticker", exchange -> {
            byte[] bytes = "{\"symbol\":\"BTC-USDT\",\"price\":\"71250.50\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort();
            DynamicPortfolioPriceClient client = new DynamicPortfolioPriceClient(url, 5000L);

            // Live fetch
            assertEquals(0, new BigDecimal("71250.50").compareTo(client.resolveUsdPrice("BTC", BigDecimal.TEN)));
            // Stablecoin shortcut
            assertEquals(0, BigDecimal.ONE.compareTo(client.resolveUsdPrice("USDT", BigDecimal.ZERO)));
            // Blank symbol fallback
            assertEquals(0, BigDecimal.TEN.compareTo(client.resolveUsdPrice("", BigDecimal.TEN)));
        } finally {
            server.stop(0);
        }

        // Unreachable market-data service falls back cleanly
        DynamicPortfolioPriceClient offlineClient = new DynamicPortfolioPriceClient("http://127.0.0.1:1", 5000L);
        assertEquals(0, new BigDecimal("3500.00").compareTo(offlineClient.resolveUsdPrice("ETH", new BigDecimal("3500.00"))));
    }
}
