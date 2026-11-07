package org.oenexa.oms.kafka;

import org.oenexa.oms.entity.OmsOrderEntity;

public interface OmsEventPublisher {
    void publishOrderCreated(OmsOrderEntity order);
    void publishOrderRouted(OmsOrderEntity order);
    void publishOrderPartiallyFilled(OmsOrderEntity order);
    void publishOrderFilled(OmsOrderEntity order);
    void publishOrderCancelled(OmsOrderEntity order);
    void publishOrderFailed(OmsOrderEntity order, String reason);
}
