package org.oenexa.liquidity.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ExecuteRouteRequest(
    String routeId,

    @NotBlank(message = "Client Order ID is required")
    String clientOrderId,

    @NotBlank(message = "Symbol is required")
    String symbol,

    @NotBlank(message = "Side is required")
    String side,

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.00000001", message = "Quantity must be positive")
    BigDecimal quantity
) {}
