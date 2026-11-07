package org.oenexa.oms.kafka;

import org.oenexa.oms.entity.OmsOrderEntity;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("test")
@Primary
public class FakeOmsEventPublisher implements OmsEventPublisher {

    private final List<String> publishedEvents = new ArrayList<>();

    @Override
    public void publishOrderCreated(OmsOrderEntity order) {
        publishedEvents.add("order.created:" + order.getClientOrderId());
    }

    @Override
    public void publishOrderRouted(OmsOrderEntity order) {
        publishedEvents.add("order.routed:" + order.getClientOrderId());
    }

    @Override
    public void publishOrderPartiallyFilled(OmsOrderEntity order) {
        publishedEvents.add("order.partially_filled:" + order.getClientOrderId());
    }

    @Override
    public void publishOrderFilled(OmsOrderEntity order) {
        publishedEvents.add("order.filled:" + order.getClientOrderId());
    }

    @Override
    public void publishOrderCancelled(OmsOrderEntity order) {
        publishedEvents.add("order.cancelled:" + order.getClientOrderId());
    }

    @Override
    public void publishOrderFailed(OmsOrderEntity order, String reason) {
        publishedEvents.add("order.failed:" + order.getClientOrderId() + ":" + reason);
    }

    public List<String> getPublishedEvents() {
        return List.copyOf(publishedEvents);
    }

    public void clear() {
        publishedEvents.clear();
    }
}
