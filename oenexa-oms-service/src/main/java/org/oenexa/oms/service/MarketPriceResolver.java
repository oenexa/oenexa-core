package org.oenexa.oms.service;

import java.math.BigDecimal;

/**
 * Real-time market price resolver for Order Management System (OMS).
 * Resolves live execution and collateral estimation prices dynamically
 * from market data feeds, live exchange tickers, and orderbook oracles.
 */
public interface MarketPriceResolver {

    /**
     * Resolves the real-time market price for a given pair (e.g. BTC-USDT, ETH-USDT, ONXC-USDT).
     *
     * @param symbol the trading pair symbol
     * @return the real-time or recent market price
     */
    BigDecimal resolvePrice(String symbol);

    /**
     * Ingests a live tick or trade price update (e.g. from Kafka trades/tickers stream).
     *
     * @param symbol the trading pair symbol
     * @param price the latest executed or mid price
     */
    void updatePrice(String symbol, BigDecimal price);
}
