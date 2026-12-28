package org.oenexa.exchange.messaging.kafka;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("test")
@Primary
public class FakeExchangeEventPublisher implements ExchangeEventPublisher {

    private final List<String> publishedEvents = new ArrayList<>();

    @Override
    public void publishExchangeConnected(ExchangeId exchangeId, String accountLabel) {
        publishedEvents.add("exchange.connected:" + exchangeId.name() + ":" + accountLabel);
    }

    @Override
    public void publishExchangeDisconnected(ExchangeId exchangeId, String reason) {
        publishedEvents.add("exchange.disconnected:" + exchangeId.name() + ":" + reason);
    }

    @Override
    public void publishOrderPlaced(ExchangeOrderResponseDto order) {
        publishedEvents.add("exchange.order.placed:" + order.clientOrderId());
    }

    @Override
    public void publishOrderFilled(ExchangeOrderResponseDto order) {
        publishedEvents.add("exchange.order.filled:" + order.clientOrderId());
    }

    @Override
    public void publishOrderCancelled(ExchangeOrderResponseDto order) {
        publishedEvents.add("exchange.order.cancelled:" + order.clientOrderId());
    }

    public List<String> getPublishedEvents() {
        return List.copyOf(publishedEvents);
    }

    public void clear() {
        publishedEvents.clear();
    }
}
