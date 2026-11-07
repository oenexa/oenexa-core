package org.oenexa.settlement.kafka;

import org.oenexa.settlement.dto.SettlementResponseDto;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("test")
@Primary
public class FakeSettlementEventPublisher implements SettlementEventPublisher {

    private final List<String> publishedEvents = new ArrayList<>();

    @Override
    public void publishSettlementStarted(String tradeId, String orderId) {
        publishedEvents.add("settlement.started:" + tradeId + ":" + orderId);
    }

    @Override
    public void publishSettlementCompleted(SettlementResponseDto settlement) {
        publishedEvents.add("settlement.completed:" + settlement.tradeId());
    }

    public List<String> getPublishedEvents() {
        return List.copyOf(publishedEvents);
    }

    public void clear() {
        publishedEvents.clear();
    }
}
