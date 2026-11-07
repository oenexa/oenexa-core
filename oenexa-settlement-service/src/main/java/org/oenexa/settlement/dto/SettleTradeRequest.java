package org.oenexa.settlement.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record SettleTradeRequest(
    @NotBlank(message = "Trade ID is required")
    String tradeId,

    @NotBlank(message = "Order ID is required")
    String orderId,

    @NotBlank(message = "Buyer User ID is required")
    String buyerUserId,

    @NotBlank(message = "Seller User ID is required")
    String sellerUserId,

    @NotBlank(message = "Symbol is required")
    String symbol,

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.00000001", message = "Price must be positive")
    BigDecimal price,

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.00000001", message = "Quantity must be positive")
    BigDecimal quantity,

    BigDecimal buyerFeeRate,
    BigDecimal sellerFeeRate,
    Boolean isExternalExchange,
    String exchangeId
) {}
