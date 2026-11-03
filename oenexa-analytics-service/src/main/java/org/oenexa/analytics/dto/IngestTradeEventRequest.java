package org.oenexa.analytics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngestTradeEventRequest {

    @NotBlank(message = "Symbol cannot be blank")
    private String symbol;

    @NotNull(message = "Price is required")
    @Positive(message = "Price must be positive")
    private BigDecimal price;

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be positive")
    private BigDecimal quantity;

    @NotNull(message = "Fee is required")
    @Builder.Default
    private BigDecimal fee = BigDecimal.ZERO;

    @Builder.Default
    private String feeCurrency = "USDT";

    private Long makerUserId;
    private Long takerUserId;
    private String correlationId;
}
