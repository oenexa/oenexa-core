package org.oenexa.exchange.gridbot.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "grid_bot_fills")
public class GridBotFillEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "bot_id", length = 64, nullable = false)
    private String botId;

    @Column(name = "grid_index", nullable = false)
    private int gridIndex;

    @Column(name = "side", length = 16, nullable = false)
    private String side;

    @Column(name = "price", precision = 24, scale = 8, nullable = false)
    private BigDecimal price;

    @Column(name = "quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal quantity;

    @Column(name = "quote_value_usdt", precision = 24, scale = 8, nullable = false)
    private BigDecimal quoteValueUsdt;

    @Column(name = "realized_profit_usdt", precision = 24, scale = 8, nullable = false)
    private BigDecimal realizedProfitUsdt = BigDecimal.ZERO;

    @Column(name = "exchange_order_id", length = 128)
    private String exchangeOrderId;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    public GridBotFillEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getBotId() { return botId; }
    public void setBotId(String botId) { this.botId = botId; }

    public int getGridIndex() { return gridIndex; }
    public void setGridIndex(int gridIndex) { this.gridIndex = gridIndex; }

    public String getSide() { return side; }
    public void setSide(String side) { this.side = side; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getQuoteValueUsdt() { return quoteValueUsdt; }
    public void setQuoteValueUsdt(BigDecimal quoteValueUsdt) { this.quoteValueUsdt = quoteValueUsdt; }

    public BigDecimal getRealizedProfitUsdt() { return realizedProfitUsdt; }
    public void setRealizedProfitUsdt(BigDecimal realizedProfitUsdt) { this.realizedProfitUsdt = realizedProfitUsdt; }

    public String getExchangeOrderId() { return exchangeOrderId; }
    public void setExchangeOrderId(String exchangeOrderId) { this.exchangeOrderId = exchangeOrderId; }

    public Instant getExecutedAt() { return executedAt; }
    public void setExecutedAt(Instant executedAt) { this.executedAt = executedAt; }
}
