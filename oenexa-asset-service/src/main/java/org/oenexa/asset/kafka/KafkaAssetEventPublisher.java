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
        Map<String, Object> event = baseEvent(EventTopics.ASSET_CREATED, asset.getSymbol());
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
        Map<String, Object> event = baseEvent(EventTopics.ASSET_UPDATED, asset.getSymbol());
        event.put("assetId", asset.getId());
        event.put("symbol", asset.getSymbol());
        event.put("tradingStatus", asset.getTradingStatus().name());

        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, asset.getSymbol(), event);
        log.info("Published asset.updated event for {}", asset.getSymbol());
    }

    @Override
    public void publishNetworkConfigured(AssetNetworkEntity network, String symbol) {
        Map<String, Object> event = baseEvent(EventTopics.ASSET_NETWORK_CONFIGURED, symbol);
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
        Map<String, Object> event = baseEvent(EventTopics.ASSET_FEES_CONFIGURED, symbol);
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
        Map<String, Object> event = baseEvent(EventTopics.ASSET_STATUS_CHANGED, symbol);
        event.put("symbol", symbol);
        event.put("statusType", statusType);
        event.put("status", status.name());

        kafkaTemplate.send(EventTopics.TOPIC_ASSET_EVENTS, symbol, event);
        log.info("Published asset.status.changed for {} {}={}", symbol, statusType, status);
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
