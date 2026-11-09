package org.oenexa.asset.kafka;

import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetNetworkEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.entity.FeeScheduleEntity;

import java.math.BigDecimal;

public interface AssetEventPublisher {
    void publishAssetCreated(AssetEntity asset);
    void publishAssetUpdated(AssetEntity asset);
    void publishNetworkConfigured(AssetNetworkEntity network, String symbol);
    void publishFeesConfigured(FeeScheduleEntity fee, String symbol);
    void publishStatusChanged(String symbol, String statusType, AssetStatus status);

    void publishAssetDiscovered(String symbol, String name, String source);
    void publishAssetListed(String symbol, String exchangeName, String tradingPair);
    void publishAssetDelisted(String symbol, String exchangeName, String tradingPair);
    void publishAssetEnabled(String symbol);
    void publishAssetDisabled(String symbol);
    void publishMarketUpdated(String symbol, BigDecimal price, BigDecimal change24h, BigDecimal marketCap);
    void publishSupplyUpdated(String symbol, BigDecimal circulatingSupply, BigDecimal totalSupply);
    void publishPriceUpdated(String symbol, BigDecimal price, String source);
}
