package org.oenexa.exchange.connector;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.common.model.OrderSide;
import org.oenexa.exchange.common.model.OrderType;
import org.oenexa.exchange.connector.venue.BinanceConnector;
import org.oenexa.exchange.connector.venue.BitstampConnector;
import org.oenexa.exchange.connector.venue.BybitConnector;
import org.oenexa.exchange.connector.venue.CoinbaseConnector;
import org.oenexa.exchange.connector.venue.KrakenConnector;
import org.oenexa.exchange.connector.venue.KuCoinConnector;
import org.oenexa.exchange.connector.venue.OkxConnector;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.market.dto.ExchangeOrderBookDto;
import org.oenexa.exchange.market.dto.ExchangeTickerDto;
import org.oenexa.exchange.market.dto.ExchangeTradeDto;
import org.oenexa.exchange.trading.dto.ExchangeBalanceDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.trading.entity.ExchangeOrderStatus;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExchangeConnectorTest {

    @Test
    @DisplayName("Given all 7 tier-1 connectors, When queried for BTC-USDT price, Then return positive prices with venue spreads")
    void testAllConnectorsPricing() {
        // Given
        List<ExchangeConnector> connectors = List.of(
            new BinanceConnector(),
            new CoinbaseConnector(),
            new KrakenConnector(),
            new OkxConnector(),
            new BybitConnector(),
            new KuCoinConnector(),
            new BitstampConnector()
        );

        // When
        for (ExchangeConnector connector : connectors) {
            BigDecimal price = connector.getPrice("BTC-USDT");

            // Then
            assertNotNull(price);
            assertTrue(price.signum() > 0, "Price for " + connector.getExchangeId() + " should be positive");

            ExchangeTickerDto ticker = connector.getTicker("BTC-USDT");
            assertNotNull(ticker);
            assertEquals(connector.getExchangeId(), ticker.exchangeId());
            assertTrue(ticker.ask().compareTo(ticker.bid()) > 0);

            ExchangeOrderBookDto ob = connector.getOrderBook("BTC-USDT", 10);
            assertNotNull(ob);
            assertEquals(10, ob.bids().size());
            assertEquals(10, ob.asks().size());
            assertTrue(ob.bids().get(0).price().compareTo(ob.asks().get(0).price()) < 0);

            assertTrue(connector.checkLatency() > 0);
            assertTrue(connector.isWebSocketConnected());
        }
    }

    @Test
    @DisplayName("Given Binance connector, When placing limit buy order, Then return valid filled order response")
    void testBinanceOrderPlacement() {
        BinanceConnector binance = new BinanceConnector();
        ExchangeOrderRequestDto request = new ExchangeOrderRequestDto(
            "CLI-ORD-001",
            "ETH-USDT",
            OrderSide.BUY,
            OrderType.LIMIT,
            new BigDecimal("3550.00"),
            new BigDecimal("2.5")
        );

        ExchangeOrderResponseDto response = binance.placeOrder(request, null);

        assertNotNull(response);
        assertEquals("CLI-ORD-001", response.clientOrderId());
        assertEquals(ExchangeId.BINANCE, response.exchangeId());
        assertEquals(ExchangeOrderStatus.FILLED, response.status());
        assertEquals(0, response.executedQuantity().compareTo(new BigDecimal("2.5")));
        assertEquals(0, response.executedVwap().compareTo(new BigDecimal("3550.00")));
        assertEquals(0, response.cumulativeQuoteQty().compareTo(new BigDecimal("8875.00000000")));
    }

    @Test
    @DisplayName("Given Coinbase connector, When cancelling active order, Then return cancelled response")
    void testCoinbaseOrderCancel() {
        CoinbaseConnector coinbase = new CoinbaseConnector();
        ExchangeOrderResponseDto response = coinbase.cancelOrder("EXCH-CB-999", "BTC-USDT", null);

        assertNotNull(response);
        assertEquals(ExchangeId.COINBASE, response.exchangeId());
        assertEquals(ExchangeOrderStatus.CANCELLED, response.status());
        assertEquals("EXCH-CB-999", response.exchangeOrderId());
    }

    @Test
    @DisplayName("Given Kraken connector, When requesting balance and trade history, Then return multi-coin assets and trade feeds")
    void testKrakenBalancesAndTrades() {
        KrakenConnector kraken = new KrakenConnector();
        List<ExchangeBalanceDto> balances = kraken.getBalances(null);
        assertNotNull(balances);
        assertFalse(balances.isEmpty());
        assertTrue(balances.stream().anyMatch(b -> b.asset().equals("USDT")));
        assertTrue(balances.stream().anyMatch(b -> b.asset().equals("BTC")));

        List<ExchangeTradeDto> trades = kraken.getTradeHistory("SOL-USDT", 20);
        assertNotNull(trades);
        assertEquals(20, trades.size());
        assertEquals(ExchangeId.KRAKEN, trades.get(0).exchangeId());
    }

    @Test
    @DisplayName("Given ExchangeConnectorRegistry and AbstractExchangeConnector edge paths, When invoked with local HTTP stub, Then covers all registry and fallback paths")
    void testRegistryAndAbstractConnectorEdgePaths() throws Exception {
        // Given: local stub HTTP server serving Binance, Coinbase, Kraken tickers (status togglable to 500)
        java.util.concurrent.atomic.AtomicInteger httpStatus = new java.util.concurrent.atomic.AtomicInteger(200);
        com.sun.net.httpserver.HttpServer http = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        http.createContext("/api/v3/ticker/price", ex -> {
            byte[] b = "{\"price\":\"65000.12\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            ex.sendResponseHeaders(httpStatus.get(), b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        http.createContext("/products/", ex -> {
            byte[] b = "{\"price\":\"3500.50\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            ex.sendResponseHeaders(httpStatus.get(), b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        http.createContext("/0/public/Ticker", ex -> {
            byte[] b = "{\"result\":{\"XBTUSDT\":{\"c\":[\"65100.00\",\"1\"]}}}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            ex.sendResponseHeaders(httpStatus.get(), b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        http.start();
        String baseUrl = "http://127.0.0.1:" + http.getAddress().getPort();

        try {
            BinanceConnector binance = new BinanceConnector();
            CoinbaseConnector coinbase = new CoinbaseConnector();
            KrakenConnector kraken = new KrakenConnector();
            OkxConnector okx = new OkxConnector();
            binance.binanceApiUrl = baseUrl;
            coinbase.coinbaseApiUrl = baseUrl;
            kraken.krakenApiUrl = baseUrl;
            okx.binanceApiUrl = baseUrl;
            binance.cacheTtlMs = 0L;
            coinbase.cacheTtlMs = 0L;
            kraken.cacheTtlMs = 0L;
            okx.cacheTtlMs = 0L;

            // Registry lookups
            ExchangeConnectorRegistry registry = new ExchangeConnectorRegistry(List.of(binance, coinbase, kraken, okx));
            assertEquals(binance, registry.getConnector(ExchangeId.BINANCE));
            assertTrue(registry.findConnector(ExchangeId.COINBASE).isPresent());
            assertTrue(registry.findConnector(ExchangeId.BITGET).isEmpty());
            assertEquals(4, registry.getAllConnectors().size());
            assertThrows(IllegalArgumentException.class, () -> registry.getConnector(ExchangeId.BITGET));

            // Venue HTTP ticker lookups + symbol normalization (null, no-hyphen USDT, non-BTC Kraken)
            assertEquals("Binance Spot", binance.getExchangeName());
            assertTrue(binance.getPrice(null).signum() > 0);
            assertTrue(binance.getPrice("BTCUSDT").signum() > 0);
            assertTrue(coinbase.getPrice("ETH-USDT").signum() > 0);
            assertTrue(kraken.getPrice("BTC-USDT").signum() > 0);
            assertTrue(kraken.getPrice("ETH-USDT").signum() > 0);
            assertTrue(okx.getPrice("SOL-USDT").signum() > 0);

            // Non-200 HTTP responses fall back cleanly for all 4 venue branches
            httpStatus.set(500);
            binance.cacheTtlMs = -1L;
            coinbase.cacheTtlMs = -1L;
            kraken.cacheTtlMs = -1L;
            okx.cacheTtlMs = -1L;
            assertTrue(binance.getPrice("XRP-USDT").signum() > 0);
            assertTrue(coinbase.getPrice("XRP-USDT").signum() > 0);
            assertTrue(kraken.getPrice("XRP-USDT").signum() > 0);
            assertTrue(okx.getPrice("XRP-USDT").signum() > 0);
            httpStatus.set(200);

            // Cache hit + expired fallback to stale cache when server stops
            binance.cacheTtlMs = 60_000L;
            BigDecimal cachedFirst = binance.getPrice("BTC-USDT");
            assertEquals(cachedFirst, binance.getPrice("BTC-USDT"));

            // Market order with null price
            ExchangeOrderResponseDto marketResp = binance.placeOrder(
                    new ExchangeOrderRequestDto("MKT-1", "BTC-USDT", OrderSide.SELL, OrderType.MARKET, null, BigDecimal.ONE),
                    null);
            assertEquals(ExchangeOrderStatus.FILLED, marketResp.status());

            // validateCredentials branches
            assertFalse(binance.validateCredentials(null));
            ExchangeCredentialsEntity creds = new ExchangeCredentialsEntity();
            assertFalse(binance.validateCredentials(creds));
            creds.setApiKeyEncrypted("  ");
            assertFalse(binance.validateCredentials(creds));
            creds.setApiKeyEncrypted("valid-key");
            assertFalse(binance.validateCredentials(creds));
            creds.setApiSecretEncrypted(" ");
            assertFalse(binance.validateCredentials(creds));
            creds.setApiSecretEncrypted("valid-secret");
            assertTrue(binance.validateCredentials(creds));

            // Stale cache fallback + static BASE_PRICES fallback when server is stopped
            http.stop(0);
            binance.cacheTtlMs = -1L;
            assertTrue(binance.getPrice("BTC-USDT").signum() > 0); // returns stale cached value
            assertTrue(binance.getPrice("UNKNOWN-PAIR").signum() > 0); // returns fallback price
        } finally {
            http.stop(0);
        }
    }
}
