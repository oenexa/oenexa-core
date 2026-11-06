package org.oenexa.asset.kafka;

import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetNetworkEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.entity.FeeScheduleEntity;

public interface AssetEventPublisher {
    void publishAssetCreated(AssetEntity asset);
    void publishAssetUpdated(AssetEntity asset);
    void publishNetworkConfigured(AssetNetworkEntity network, String symbol);
    void publishFeesConfigured(FeeScheduleEntity fee, String symbol);
    void publishStatusChanged(String symbol, String statusType, AssetStatus status);
}
