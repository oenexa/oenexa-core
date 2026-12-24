package org.oenexa.exchange.intelligence;

import org.oenexa.exchange.connector.ExchangeConnector;
import org.oenexa.exchange.connector.ExchangeConnectorRegistry;
import org.oenexa.exchange.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.entity.ExchangeId;
import org.oenexa.exchange.entity.OrderSide;
import org.oenexa.exchange.entity.OrderType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Phase 4 Copy Trading Engine.
 * Manages verified lead traders, follower subscriptions with proportional allocation
 * and risk caps, and deterministic signal replication across exchange connectors.
 */
@Service
public class CopyTradingService {

    @Value("${oenexa.copytrading.max-profit-share-percent:30.00}")
    private BigDecimal maxProfitSharePercent = new BigDecimal("30.00");

    @Value("${oenexa.copytrading.min-allocation-usdt:50.00}")
    private BigDecimal minAllocationUsdt = new BigDecimal("50.00");

    @Value("${oenexa.copytrading.max-allocation-usdt:500000.00}")
    private BigDecimal maxAllocationUsdt = new BigDecimal("500000.00");

    @Value("${oenexa.copytrading.max-copy-ratio:5.00}")
    private BigDecimal maxCopyRatio = new BigDecimal("5.00");

    private final ExchangeConnectorRegistry connectorRegistry;
    private final Map<String, LeadTraderProfile> leadTraders = new ConcurrentHashMap<>();
    private final Map<String, CopySubscription> subscriptions = new ConcurrentHashMap<>();

    public CopyTradingService(ExchangeConnectorRegistry connectorRegistry) {
        this.connectorRegistry = connectorRegistry;
    }

    public record RegisterLeadTraderRequest(
            String traderId,
            String displayName,
            String strategyName,
            BigDecimal profitSharePercent
    ) {}

    public record LeadTraderProfile(
            String traderId,
            String displayName,
            String strategyName,
            BigDecimal profitSharePercent,
            int followerCount,
            int replicatedTradesCount,
            boolean active,
            Instant registeredAt
    ) {}

    public record SubscribeFollowerRequest(
            String followerUserId,
            String leadTraderId,
            BigDecimal allocatedUsdt,
            BigDecimal copyRatio,
            BigDecimal maxOrderUsdt
    ) {}

    public record CopySubscription(
            String subscriptionId,
            String followerUserId,
            String leadTraderId,
            BigDecimal allocatedUsdt,
            BigDecimal copyRatio,
            BigDecimal maxOrderUsdt,
            boolean active,
            Instant createdAt
    ) {}

    public record LeadTradeSignalRequest(
            String leadTraderId,
            ExchangeId exchangeId,
            String symbol,
            OrderSide side,
            BigDecimal leadQuantity,
            BigDecimal price
    ) {}

    public record ReplicatedOrderResult(
            String subscriptionId,
            String followerUserId,
            String symbol,
            OrderSide side,
            BigDecimal executedQuantity,
            BigDecimal executionPrice,
            String exchangeOrderId,
            String status
    ) {}

    public LeadTraderProfile registerLeadTrader(RegisterLeadTraderRequest request) {
        if (request == null || isBlank(request.traderId()) || isBlank(request.displayName())) {
            throw new IllegalArgumentException("traderId and displayName are required");
        }
        BigDecimal profitShare = request.profitSharePercent() != null ? request.profitSharePercent() : BigDecimal.ZERO;
        if (profitShare.compareTo(BigDecimal.ZERO) < 0 || profitShare.compareTo(maxProfitSharePercent) > 0) {
            throw new IllegalArgumentException("profitSharePercent must be between 0 and " + maxProfitSharePercent);
        }
        String id = request.traderId().trim();
        LeadTraderProfile profile = new LeadTraderProfile(
                id,
                request.displayName().trim(),
                isBlank(request.strategyName()) ? "Spot Momentum" : request.strategyName().trim(),
                profitShare.setScale(2, RoundingMode.HALF_UP),
                0,
                0,
                true,
                Instant.now()
        );
        leadTraders.put(id, profile);
        return profile;
    }

    public List<LeadTraderProfile> listLeadTraders() {
        return leadTraders.values().stream()
                .sorted(Comparator.comparing(LeadTraderProfile::registeredAt).reversed())
                .toList();
    }

    public CopySubscription subscribe(SubscribeFollowerRequest request) {
        if (request == null || isBlank(request.followerUserId()) || isBlank(request.leadTraderId())) {
            throw new IllegalArgumentException("followerUserId and leadTraderId are required");
        }
        String leadId = request.leadTraderId().trim();
        LeadTraderProfile lead = leadTraders.get(leadId);
        if (lead == null || !lead.active()) {
            throw new IllegalArgumentException("Active lead trader not found: " + leadId);
        }
        if (request.allocatedUsdt() == null
                || request.allocatedUsdt().compareTo(minAllocationUsdt) < 0
                || request.allocatedUsdt().compareTo(maxAllocationUsdt) > 0) {
            throw new IllegalArgumentException("allocatedUsdt must be between " + minAllocationUsdt + " and " + maxAllocationUsdt);
        }
        BigDecimal ratio = request.copyRatio() != null ? request.copyRatio() : BigDecimal.ONE;
        if (ratio.compareTo(BigDecimal.ZERO) <= 0 || ratio.compareTo(maxCopyRatio) > 0) {
            throw new IllegalArgumentException("copyRatio must be between 0 (exclusive) and " + maxCopyRatio);
        }
        BigDecimal maxOrder = request.maxOrderUsdt() != null && request.maxOrderUsdt().compareTo(BigDecimal.ZERO) > 0
                ? request.maxOrderUsdt().min(request.allocatedUsdt())
                : request.allocatedUsdt();

        String subId = "cp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        CopySubscription sub = new CopySubscription(
                subId,
                request.followerUserId().trim(),
                leadId,
                request.allocatedUsdt().setScale(2, RoundingMode.HALF_UP),
                ratio.setScale(4, RoundingMode.HALF_UP),
                maxOrder.setScale(2, RoundingMode.HALF_UP),
                true,
                Instant.now()
        );
        subscriptions.put(subId, sub);
        leadTraders.put(leadId, new LeadTraderProfile(
                lead.traderId(), lead.displayName(), lead.strategyName(), lead.profitSharePercent(),
                lead.followerCount() + 1, lead.replicatedTradesCount(), lead.active(), lead.registeredAt()
        ));
        return sub;
    }

    public CopySubscription unsubscribe(String subscriptionId) {
        CopySubscription existing = subscriptions.get(subscriptionId);
        if (existing == null) {
            throw new IllegalArgumentException("Subscription not found: " + subscriptionId);
        }
        if (!existing.active()) {
            return existing;
        }
        CopySubscription inactive = new CopySubscription(
                existing.subscriptionId(), existing.followerUserId(), existing.leadTraderId(),
                existing.allocatedUsdt(), existing.copyRatio(), existing.maxOrderUsdt(),
                false, existing.createdAt()
        );
        subscriptions.put(subscriptionId, inactive);
        LeadTraderProfile lead = leadTraders.get(existing.leadTraderId());
        if (lead != null && lead.followerCount() > 0) {
            leadTraders.put(lead.traderId(), new LeadTraderProfile(
                    lead.traderId(), lead.displayName(), lead.strategyName(), lead.profitSharePercent(),
                    lead.followerCount() - 1, lead.replicatedTradesCount(), lead.active(), lead.registeredAt()
            ));
        }
        return inactive;
    }

    public List<CopySubscription> listSubscriptions(String followerUserId) {
        return subscriptions.values().stream()
                .filter(s -> isBlank(followerUserId) || s.followerUserId().equals(followerUserId.trim()))
                .sorted(Comparator.comparing(CopySubscription::createdAt).reversed())
                .toList();
    }

    public List<ReplicatedOrderResult> replicateLeadTrade(LeadTradeSignalRequest signal) {
        if (signal == null || isBlank(signal.leadTraderId()) || isBlank(signal.symbol())
                || signal.side() == null || signal.leadQuantity() == null
                || signal.leadQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Valid leadTraderId, symbol, side, and positive leadQuantity are required");
        }
        String leadId = signal.leadTraderId().trim();
        LeadTraderProfile lead = leadTraders.get(leadId);
        if (lead == null || !lead.active()) {
            throw new IllegalArgumentException("Active lead trader not found: " + leadId);
        }

        ExchangeId targetExchange = signal.exchangeId() != null ? signal.exchangeId() : ExchangeId.BINANCE;
        ExchangeConnector connector = connectorRegistry.getConnector(targetExchange);
        BigDecimal refPrice = signal.price() != null && signal.price().compareTo(BigDecimal.ZERO) > 0
                ? signal.price()
                : connector.getPrice(signal.symbol());

        List<ReplicatedOrderResult> results = new ArrayList<>();
        for (CopySubscription sub : subscriptions.values()) {
            if (!sub.active() || !sub.leadTraderId().equals(leadId)) {
                continue;
            }
            BigDecimal desiredQty = signal.leadQuantity().multiply(sub.copyRatio()).setScale(6, RoundingMode.DOWN);
            BigDecimal maxQtyByCap = sub.maxOrderUsdt().divide(refPrice, 6, RoundingMode.DOWN);
            BigDecimal finalQty = desiredQty.min(maxQtyByCap);
            if (finalQty.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            ExchangeOrderRequestDto orderReq = new ExchangeOrderRequestDto(
                    "copy_" + sub.subscriptionId() + "_" + UUID.randomUUID().toString().substring(0, 8),
                    signal.symbol(),
                    signal.side(),
                    OrderType.MARKET,
                    refPrice,
                    finalQty
            );
            ExchangeOrderResponseDto resp = connector.placeOrder(orderReq, null);
            results.add(new ReplicatedOrderResult(
                    sub.subscriptionId(),
                    sub.followerUserId(),
                    signal.symbol(),
                    signal.side(),
                    finalQty,
                    resp.price(),
                    resp.exchangeOrderId(),
                    resp.status().name()
            ));
        }

        leadTraders.put(leadId, new LeadTraderProfile(
                lead.traderId(), lead.displayName(), lead.strategyName(), lead.profitSharePercent(),
                lead.followerCount(), lead.replicatedTradesCount() + results.size(), lead.active(), lead.registeredAt()
        ));
        return results;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
