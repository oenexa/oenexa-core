package org.oenexa.asset.kafka;

import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetNetworkEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.entity.FeeScheduleEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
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

    @Override
    public void publishAssetDiscovered(String symbol, String name, String source) {
        publishedEvents.add("discovered:" + symbol + ":" + source);
    }

    @Override
    public void publishAssetListed(String symbol, String exchangeName, String tradingPair) {
        publishedEvents.add("listed:" + symbol + ":" + exchangeName + ":" + tradingPair);
    }

    @Override
    public void publishAssetDelisted(String symbol, String exchangeName, String tradingPair) {
        publishedEvents.add("delisted:" + symbol + ":" + exchangeName);
    }

    @Override
    public void publishAssetEnabled(String symbol) {
        publishedEvents.add("enabled:" + symbol);
    }

    @Override
    public void publishAssetDisabled(String symbol) {
        publishedEvents.add("disabled:" + symbol);
    }

    @Override
    public void publishMarketUpdated(String symbol, BigDecimal price, BigDecimal change24h, BigDecimal marketCap) {
        publishedEvents.add("market.updated:" + symbol + ":" + price);
    }

    @Override
    public void publishSupplyUpdated(String symbol, BigDecimal circulatingSupply, BigDecimal totalSupply) {
        publishedEvents.add("supply.updated:" + symbol + ":" + circulatingSupply);
    }

    @Override
    public void publishPriceUpdated(String symbol, BigDecimal price, String source) {
        publishedEvents.add("price.updated:" + symbol + ":" + price + ":" + source);
    }

    public List<Object> getPublishedEvents() {
        return new ArrayList<>(publishedEvents);
    }

    public void clear() {
        publishedEvents.clear();
    }
}
