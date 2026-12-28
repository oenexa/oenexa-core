package org.oenexa.exchange.gridbot.engine;

import org.oenexa.exchange.gridbot.dto.GridLevelDto;
import org.oenexa.exchange.gridbot.model.GridSide;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * In-memory mutable state for a single price level within a Spot Grid Bot.
 */
public final class MutableGridLevel {

    private final int index;
    private final BigDecimal price;
    private GridSide side;
    private final BigDecimal quantity;
    private boolean filled;
    private String pendingOrderId;
    private GridSide pendingOrderSide;
    private String lastOrderId;
    private Instant lastFilledAt;

    public MutableGridLevel(int index, BigDecimal price, GridSide side, BigDecimal quantity) {
        this.index = index;
        this.price = price;
        this.side = side;
        this.quantity = quantity;
    }

    public int getIndex() {
        return index;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public GridSide getSide() {
        return side;
    }

    public void setSide(GridSide side) {
        this.side = side;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public boolean isFilled() {
        return filled;
    }

    public void setFilled(boolean filled) {
        this.filled = filled;
    }

    public String getPendingOrderId() {
        return pendingOrderId;
    }

    public void setPendingOrderId(String pendingOrderId) {
        this.pendingOrderId = pendingOrderId;
    }

    public GridSide getPendingOrderSide() {
        return pendingOrderSide;
    }

    public void setPendingOrderSide(GridSide pendingOrderSide) {
        this.pendingOrderSide = pendingOrderSide;
    }

    public String getLastOrderId() {
        return lastOrderId;
    }

    public void setLastOrderId(String lastOrderId) {
        this.lastOrderId = lastOrderId;
    }

    public Instant getLastFilledAt() {
        return lastFilledAt;
    }

    public void setLastFilledAt(Instant lastFilledAt) {
        this.lastFilledAt = lastFilledAt;
    }

    public GridLevelDto toDto() {
        return new GridLevelDto(
                index,
                price,
                side,
                quantity,
                filled,
                pendingOrderId,
                pendingOrderSide,
                lastOrderId,
                lastFilledAt
        );
    }
}
