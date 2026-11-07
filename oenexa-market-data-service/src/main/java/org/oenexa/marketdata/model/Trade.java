package org.oenexa.marketdata.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Trade {
    private String tradeId;
    private String symbol;
    private BigDecimal price;
    private BigDecimal quantity;
    private String side; // BUY, SELL
    private Instant timestamp;
}
