package org.oenexa.oms.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.oenexa.oms.entity.OrderSide;
import org.oenexa.oms.entity.OrderType;

import java.math.BigDecimal;

public record CreateOrderRequest(
    String clientOrderId,

    @NotBlank(message = "User ID is required")
    String userId,

    @NotBlank(message = "Symbol is required")
    String symbol,

    @NotNull(message = "Side is required")
    OrderSide side,

    @NotNull(message = "Order type is required")
    OrderType orderType,

    BigDecimal price,

    BigDecimal stopPrice,

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.00000001", message = "Quantity must be positive")
    BigDecimal quantity,

    BigDecimal icebergVisibleQty
) {}
