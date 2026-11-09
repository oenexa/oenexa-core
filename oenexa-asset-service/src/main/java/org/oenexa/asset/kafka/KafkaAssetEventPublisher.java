package org.oenexa.asset.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetNetworkEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.entity.FeeScheduleEntity;
import org.oenexa.common.event.EventTopics;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
@Profile("!test")
@RequiredArgsConstructor
@Slf4j
public class KafkaAssetEventPublisher implements AssetEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public void publishAssetCreated(AssetEntity asset) {
        Map<String, Object> event = baseEvent("asset.created", asset.getSymbol());
        event.put("assetId", asset.getId());
        event.put("symbol", asset.getSymbol());
        event.put("name", asset.getName());
        event.put("decimals", asset.getDecimals());
        event.put("tradingStatus", asset.getTradingStatus().name());
        event.put("depositStatus", asset.getDepositStatus().name());
        event.put("withdrawalStatus", asset.getWithdrawalStatus().name());

        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, asset.getSymbol(), event);
        log.info("Published asset.created event for {}", asset.getSymbol());
    }

    @Override
    public void publishAssetUpdated(AssetEntity asset) {
        Map<String, Object> event = baseEvent("asset.updated", asset.getSymbol());
        event.put("assetId", asset.getId());
        event.put("symbol", asset.getSymbol());
        event.put("tradingStatus", asset.getTradingStatus().name());

        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, asset.getSymbol(), event);
        log.info("Published asset.updated event for {}", asset.getSymbol());
    }

    @Override
    public void publishNetworkConfigured(AssetNetworkEntity network, String symbol) {
        Map<String, Object> event = baseEvent("asset.network.configured", symbol);
        event.put("networkId", network.getId());
        event.put("symbol", symbol);
        event.put("blockchain", network.getBlockchain());
        event.put("networkName", network.getNetworkName());
        event.put("contractAddress", network.getContractAddress());
        event.put("decimals", network.getDecimals());
        event.put("withdrawalFee", network.getWithdrawalFee());

        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
        log.info("Published asset.network.configured event for {} on {}", symbol, network.getBlockchain());
    }

    @Override
    public void publishFeesConfigured(FeeScheduleEntity fee, String symbol) {
        Map<String, Object> event = baseEvent("asset.fees.configured", symbol);
        event.put("feeId", fee.getId());
        event.put("symbol", symbol);
        event.put("tier", fee.getTier());
        event.put("makerFeePercent", fee.getMakerFeePercent());
        event.put("takerFeePercent", fee.getTakerFeePercent());
        event.put("fixedWithdrawalFee", fee.getFixedWithdrawalFee());

        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
        log.info("Published asset.fees.configured event for {} tier {}", symbol, fee.getTier());
    }

    @Override
    public void publishStatusChanged(String symbol, String statusType, AssetStatus status) {
        Map<String, Object> event = baseEvent("asset.status.changed", symbol);
        event.put("symbol", symbol);
        event.put("statusType", statusType);
        event.put("status", status.name());

        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
        log.info("Published asset.status.changed for {} {}={}", symbol, statusType, status);
    }

    @Override
    public void publishAssetDiscovered(String symbol, String name, String source) {
        Map<String, Object> event = baseEvent("asset.discovered", symbol);
        event.put("symbol", symbol);
        event.put("name", name);
        event.put("source", source);
        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
        log.info("Published asset.discovered for {} from {}", symbol, source);
    }

    @Override
    public void publishAssetListed(String symbol, String exchangeName, String tradingPair) {
        Map<String, Object> event = baseEvent("asset.listed", symbol);
        event.put("symbol", symbol);
        event.put("exchangeName", exchangeName);
        event.put("tradingPair", tradingPair);
        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
        log.info("Published asset.listed for {} on {}:{}", symbol, exchangeName, tradingPair);
    }

    @Override
    public void publishAssetDelisted(String symbol, String exchangeName, String tradingPair) {
        Map<String, Object> event = baseEvent("asset.delisted", symbol);
        event.put("symbol", symbol);
        event.put("exchangeName", exchangeName);
        event.put("tradingPair", tradingPair);
        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
        log.info("Published asset.delisted for {} on {}", symbol, exchangeName);
    }

    @Override
    public void publishAssetEnabled(String symbol) {
        Map<String, Object> event = baseEvent("asset.enabled", symbol);
        event.put("symbol", symbol);
        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
        log.info("Published asset.enabled for {}", symbol);
    }

    @Override
    public void publishAssetDisabled(String symbol) {
        Map<String, Object> event = baseEvent("asset.disabled", symbol);
        event.put("symbol", symbol);
        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
        log.info("Published asset.disabled for {}", symbol);
    }

    @Override
    public void publishMarketUpdated(String symbol, BigDecimal price, BigDecimal change24h, BigDecimal marketCap) {
        Map<String, Object> event = baseEvent("asset.market.updated", symbol);
        event.put("symbol", symbol);
        event.put("price", price);
        event.put("change24h", change24h);
        event.put("marketCap", marketCap);
        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
    }

    @Override
    public void publishSupplyUpdated(String symbol, BigDecimal circulatingSupply, BigDecimal totalSupply) {
        Map<String, Object> event = baseEvent("asset.supply.updated", symbol);
        event.put("symbol", symbol);
        event.put("circulatingSupply", circulatingSupply);
        event.put("totalSupply", totalSupply);
        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
    }

    @Override
    public void publishPriceUpdated(String symbol, BigDecimal price, String source) {
        Map<String, Object> event = baseEvent("asset.price.updated", symbol);
        event.put("symbol", symbol);
        event.put("price", price);
        event.put("source", source);
        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
    }

    private Map<String, Object> baseEvent(String eventType, String symbol) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId", UUID.randomUUID().toString());
        event.put("eventType", eventType);
        event.put("timestamp", Instant.now().toString());
        event.put("aggregateId", symbol);
        return event;
    }
}
