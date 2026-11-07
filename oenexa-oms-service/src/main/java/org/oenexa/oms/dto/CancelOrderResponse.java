package org.oenexa.oms.dto;

import org.oenexa.oms.entity.OmsOrderStatus;

public record CancelOrderResponse(
    String orderId,
    String clientOrderId,
    OmsOrderStatus status,
    String message
) {}
