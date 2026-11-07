package org.oenexa.marketdata.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.marketdata.model.Kline;
import org.oenexa.marketdata.model.MarketStats;
import org.oenexa.marketdata.model.OrderBookSnapshot;
import org.oenexa.marketdata.model.Ticker;
import org.oenexa.marketdata.model.Trade;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("MarketDataController Integration Tests")
class MarketDataControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/market";
    }

    @Test
    @DisplayName("GET /api/v1/market/ticker returns all tickers when no symbol provided")
    void testGetAllTickersHttp() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/ticker"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        List<Ticker> list = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertTrue(list.size() >= 14);
        assertTrue(list.stream().anyMatch(t -> t.getSymbol().equals("BTC-USDT")));
    }

    @Test
    @DisplayName("GET /api/v1/market/ticker?symbol=ETH-USDT returns single ticker")
    void testGetSingleTickerHttp() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/ticker?symbol=ETH-USDT"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        Ticker ticker = objectMapper.readValue(resp.body(), Ticker.class);
        assertEquals("ETH-USDT", ticker.getSymbol());
        assertNotNull(ticker.getPrice());
    }

    @Test
    @DisplayName("GET /api/v1/market/orderbook returns orderbook snapshot with depth")
    void testGetOrderBookHttp() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/orderbook?symbol=SOL-USDT&depth=15"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        OrderBookSnapshot ob = objectMapper.readValue(resp.body(), OrderBookSnapshot.class);
        assertEquals("SOL-USDT", ob.getSymbol());
        assertEquals(15, ob.getBids().size());
        assertEquals(15, ob.getAsks().size());
    }

    @Test
    @DisplayName("GET /api/v1/market/trades returns recent executed trades")
    void testGetTradesHttp() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/trades?symbol=BTC-USDT&limit=20"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        List<Trade> trades = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertEquals(20, trades.size());
        assertEquals("BTC-USDT", trades.get(0).getSymbol());
    }

    @Test
    @DisplayName("GET /api/v1/market/klines returns candlestick data")
    void testGetKlinesHttp() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/klines?symbol=BTC-USDT&interval=1h&limit=30"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        List<Kline> klines = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertEquals(30, klines.size());
        assertEquals("BTC-USDT", klines.get(0).getSymbol());
    }

    @Test
    @DisplayName("GET /api/v1/market/24hr returns 24hr statistics")
    void testGet24hrStatsHttp() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/24hr?symbol=AVAX-USDT"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        MarketStats stats = objectMapper.readValue(resp.body(), MarketStats.class);
        assertEquals("AVAX-USDT", stats.getSymbol());
        assertNotNull(stats.getVolume());
        assertNotNull(stats.getSpread());
    }
}
