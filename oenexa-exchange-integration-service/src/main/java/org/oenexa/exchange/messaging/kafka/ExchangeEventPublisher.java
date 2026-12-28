package org.oenexa.exchange.messaging.kafka;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;

public interface ExchangeEventPublisher {
    void publishExchangeConnected(ExchangeId exchangeId, String accountLabel);
    void publishExchangeDisconnected(ExchangeId exchangeId, String reason);
    void publishOrderPlaced(ExchangeOrderResponseDto order);
    void publishOrderFilled(ExchangeOrderResponseDto order);
    void publishOrderCancelled(ExchangeOrderResponseDto order);
}
