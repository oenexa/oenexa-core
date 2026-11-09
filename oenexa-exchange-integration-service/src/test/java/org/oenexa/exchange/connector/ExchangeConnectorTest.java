package org.oenexa.exchange.connector;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.dto.*;
import org.oenexa.exchange.entity.*;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExchangeConnectorTest {

    @Test
    @DisplayName("Given all 7 tier-1 connectors, When queried for BTC-USDT price, Then return realistic non-zero prices with venue spread")
    void testAllConnectorsPricing() {
        List<ExchangeConnector> connectors = List.of(
            new BinanceConnector(),
            new CoinbaseConnector(),
            new KrakenConnector(),
            new OkxConnector(),
            new BybitConnector(),
            new KuCoinConnector(),
            new BitstampConnector()
        );

        for (ExchangeConnector connector : connectors) {
            BigDecimal price = connector.getPrice("BTC-USDT");
            assertNotNull(price);
            assertTrue(price.compareTo(new BigDecimal("50000")) > 0, "Price for " + connector.getExchangeId() + " should be > 50000");
            assertTrue(price.compareTo(new BigDecimal("200000")) < 0, "Price for " + connector.getExchangeId() + " should be < 200000");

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
}
