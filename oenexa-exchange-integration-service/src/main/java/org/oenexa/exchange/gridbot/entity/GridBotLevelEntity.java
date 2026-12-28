package org.oenexa.exchange.gridbot.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "grid_bot_levels")
public class GridBotLevelEntity {

    @Id
    @Column(name = "id", length = 80, nullable = false)
    private String id;

    @Column(name = "bot_id", length = 64, nullable = false)
    private String botId;

    @Column(name = "level_index", nullable = false)
    private int levelIndex;

    @Column(name = "price", precision = 24, scale = 8, nullable = false)
    private BigDecimal price;

    @Column(name = "side", length = 16, nullable = false)
    private String side;

    @Column(name = "quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal quantity;

    @Column(name = "filled", nullable = false)
    private boolean filled;

    @Column(name = "pending_order_id", length = 128)
    private String pendingOrderId;

    @Column(name = "pending_order_side", length = 16)
    private String pendingOrderSide;

    @Column(name = "last_order_id", length = 128)
    private String lastOrderId;

    @Column(name = "last_filled_at")
    private Instant lastFilledAt;

    public GridBotLevelEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getBotId() { return botId; }
    public void setBotId(String botId) { this.botId = botId; }

    public int getLevelIndex() { return levelIndex; }
    public void setLevelIndex(int levelIndex) { this.levelIndex = levelIndex; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public String getSide() { return side; }
    public void setSide(String side) { this.side = side; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public boolean isFilled() { return filled; }
    public void setFilled(boolean filled) { this.filled = filled; }

    public String getPendingOrderId() { return pendingOrderId; }
    public void setPendingOrderId(String pendingOrderId) { this.pendingOrderId = pendingOrderId; }

    public String getPendingOrderSide() { return pendingOrderSide; }
    public void setPendingOrderSide(String pendingOrderSide) { this.pendingOrderSide = pendingOrderSide; }

    public String getLastOrderId() { return lastOrderId; }
    public void setLastOrderId(String lastOrderId) { this.lastOrderId = lastOrderId; }

    public Instant getLastFilledAt() { return lastFilledAt; }
    public void setLastFilledAt(Instant lastFilledAt) { this.lastFilledAt = lastFilledAt; }
}
