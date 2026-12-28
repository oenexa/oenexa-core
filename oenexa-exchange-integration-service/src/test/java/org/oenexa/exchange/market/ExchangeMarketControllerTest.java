package org.oenexa.exchange.market;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.market.dto.ExchangeOrderBookDto;
import org.oenexa.exchange.market.dto.ExchangeStatusDto;
import org.oenexa.exchange.market.dto.ExchangeTickerDto;
import org.oenexa.exchange.market.entity.ExchangeAccountStatus;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("ExchangeMarketController Integration Tests")
class ExchangeMarketControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/exchanges";
    }

    @Test
    @DisplayName("GET /api/v1/exchanges/status returns all 8 tier-1 exchanges including Bitget")
    void testGetAllStatuses() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/status"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        List<ExchangeStatusDto> list = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertEquals(8, list.size());
        assertTrue(list.stream().anyMatch(s -> s.exchangeId() == ExchangeId.BINANCE));
        assertTrue(list.stream().anyMatch(s -> s.exchangeId() == ExchangeId.COINBASE));
        assertTrue(list.stream().anyMatch(s -> s.exchangeId() == ExchangeId.KRAKEN));
        assertTrue(list.stream().anyMatch(s -> s.exchangeId() == ExchangeId.BITGET));
        assertTrue(list.stream().allMatch(s -> s.status() == ExchangeAccountStatus.ONLINE));
    }

    @Test
    @DisplayName("GET /api/v1/exchanges/{exchangeId}/status and trades return single venue status and recent trades")
    void testGetSingleStatusAndTradeHistory() throws Exception {
        HttpResponse<String> statusResp = httpClient.send(
            HttpRequest.newBuilder().uri(URI.create(getBaseUrl() + "/BITGET/status")).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        assertEquals(200, statusResp.statusCode());
        ExchangeStatusDto bitgetStatus = objectMapper.readValue(statusResp.body(), ExchangeStatusDto.class);
        assertEquals(ExchangeId.BITGET, bitgetStatus.exchangeId());

        HttpResponse<String> tradesResp = httpClient.send(
            HttpRequest.newBuilder().uri(URI.create(getBaseUrl() + "/BITGET/trades/BTC-USDT?limit=5")).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        assertEquals(200, tradesResp.statusCode());
        List<Map<String, Object>> trades = objectMapper.readValue(tradesResp.body(), new TypeReference<>() {});
        assertEquals(5, trades.size());
    }

    @Test
    @DisplayName("GET /api/v1/exchanges/{exchangeId}/ticker/{symbol} returns live ticker")
    void testGetTicker() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/BINANCE/ticker/BTC-USDT"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ExchangeTickerDto ticker = objectMapper.readValue(resp.body(), ExchangeTickerDto.class);
        assertEquals(ExchangeId.BINANCE, ticker.exchangeId());
        assertEquals("BTC-USDT", ticker.symbol());
        assertNotNull(ticker.price());
        assertTrue(ticker.ask().compareTo(ticker.bid()) > 0);
    }

    @Test
    @DisplayName("GET /api/v1/exchanges/{exchangeId}/orderbook/{symbol} returns L2 depth")
    void testGetOrderBook() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/COINBASE/orderbook/ETH-USDT?depth=15"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        ExchangeOrderBookDto ob = objectMapper.readValue(resp.body(), ExchangeOrderBookDto.class);
        assertEquals(ExchangeId.COINBASE, ob.exchangeId());
        assertEquals("ETH-USDT", ob.symbol());
        assertEquals(15, ob.bids().size());
        assertEquals(15, ob.asks().size());
    }

    @Test
    @DisplayName("GET /api/v1/exchanges/{exchangeId}/price/{symbol} returns current price")
    void testGetPrice() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/OKX/price/SOL-USDT"))
            .GET()
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        Map<String, Object> map = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        assertEquals("OKX", map.get("exchangeId"));
        assertEquals("SOL-USDT", map.get("symbol"));
        assertNotNull(map.get("price"));
    }
}
