package org.oenexa.asset.service;

import org.oenexa.asset.dto.CoinMarketStats;

import java.util.Map;

public interface CoinMarketDataService {
    CoinMarketStats getMarketStats(String symbol);
    Map<String, CoinMarketStats> getAllMarketStats();
}
