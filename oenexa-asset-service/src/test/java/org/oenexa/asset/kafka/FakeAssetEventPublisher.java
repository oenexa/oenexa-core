package org.oenexa.asset.kafka;

import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetNetworkEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.entity.FeeScheduleEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("test")
public class FakeAssetEventPublisher implements AssetEventPublisher {

    private final List<Object> publishedEvents = new ArrayList<>();

    @Override
    public void publishAssetCreated(AssetEntity asset) {
        publishedEvents.add(asset);
    }

    @Override
    public void publishAssetUpdated(AssetEntity asset) {
        publishedEvents.add(asset);
    }

    @Override
    public void publishNetworkConfigured(AssetNetworkEntity network, String symbol) {
        publishedEvents.add(network);
    }

    @Override
    public void publishFeesConfigured(FeeScheduleEntity fee, String symbol) {
        publishedEvents.add(fee);
    }

    @Override
    public void publishStatusChanged(String symbol, String statusType, AssetStatus status) {
        publishedEvents.add(symbol + ":" + statusType + ":" + status);
    }

    public List<Object> getPublishedEvents() {
        return new ArrayList<>(publishedEvents);
    }

    public void clear() {
        publishedEvents.clear();
    }
}
