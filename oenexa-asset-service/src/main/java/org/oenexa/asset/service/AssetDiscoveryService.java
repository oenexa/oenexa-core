package org.oenexa.asset.service;

import org.oenexa.asset.dto.AssetDiscoverySummary;

public interface AssetDiscoveryService {
    AssetDiscoverySummary runDiscoveryAndSync();
    void syncMarketAndSupplyMetrics();
}
