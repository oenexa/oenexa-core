package org.oenexa.exchange.gridbot.dto;

import org.oenexa.exchange.gridbot.model.GridSide;

import java.math.BigDecimal;
import java.time.Instant;

public record GridLevelDto(
        int index,
        BigDecimal price,
        GridSide side,
        BigDecimal quantity,
        boolean filled,
        String pendingOrderId,
        GridSide pendingOrderSide,
        String lastOrderId,
        Instant lastFilledAt
) {}
