package org.oenexa.settlement.kafka;

import org.oenexa.settlement.dto.SettlementResponseDto;

public interface SettlementEventPublisher {
    void publishSettlementStarted(String tradeId, String orderId);
    void publishSettlementCompleted(SettlementResponseDto settlement);
}
