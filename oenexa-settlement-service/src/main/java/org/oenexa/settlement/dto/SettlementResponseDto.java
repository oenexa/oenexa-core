package org.oenexa.settlement.dto;

import org.oenexa.settlement.entity.SettlementStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record SettlementResponseDto(
    String settlementId,
    String tradeId,
    String orderId,
    String buyerUserId,
    String sellerUserId,
    String symbol,
    String baseCurrency,
    String quoteCurrency,
    BigDecimal price,
    BigDecimal quantity,
    BigDecimal quoteAmount,
    BigDecimal buyerFee,
    String buyerFeeCurrency,
    BigDecimal sellerFee,
    String sellerFeeCurrency,
    BigDecimal totalPlatformRevenue,
    Boolean isExternalExchange,
    String exchangeId,
    SettlementStatus status,
    Instant settledAt
) {}
