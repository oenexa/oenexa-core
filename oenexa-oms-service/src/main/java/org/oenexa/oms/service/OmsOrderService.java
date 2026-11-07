package org.oenexa.oms.service;

import org.oenexa.oms.dto.CancelOrderResponse;
import org.oenexa.oms.dto.CreateOrderRequest;
import org.oenexa.oms.dto.OrderResponseDto;
import org.oenexa.oms.entity.OmsOrderStatus;

import java.math.BigDecimal;
import java.util.List;

public interface OmsOrderService {
    OrderResponseDto createOrder(CreateOrderRequest request);
    OrderResponseDto getOrder(String orderId);
    OrderResponseDto getOrderByClientOrderId(String clientOrderId);
    List<OrderResponseDto> getOrdersByUser(String userId, OmsOrderStatus status);
    CancelOrderResponse cancelOrder(String orderId, String userId);
    OrderResponseDto recordExecution(String parentOrderId, String childOrderId, String exchangeId, String tradeId, BigDecimal price, BigDecimal quantity, BigDecimal fee);
}
