package org.oenexa.oms.dto;

import org.oenexa.oms.entity.OmsOrderStatus;
import java.math.BigDecimal;

public record ChildOrderSummaryDto(
    String childOrderId,
    String exchangeId,
    BigDecimal allocatedQuantity,
    BigDecimal executedQuantity,
    BigDecimal price,
    OmsOrderStatus status
) {}
