package org.oenexa.exchange.kafka;

import org.oenexa.exchange.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.entity.ExchangeId;

public interface ExchangeEventPublisher {
    void publishExchangeConnected(ExchangeId exchangeId, String accountLabel);
    void publishExchangeDisconnected(ExchangeId exchangeId, String reason);
    void publishOrderPlaced(ExchangeOrderResponseDto order);
    void publishOrderFilled(ExchangeOrderResponseDto order);
    void publishOrderCancelled(ExchangeOrderResponseDto order);
}
