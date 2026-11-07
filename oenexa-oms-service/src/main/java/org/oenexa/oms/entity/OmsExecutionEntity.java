package org.oenexa.oms.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "oms_order_executions")
public class OmsExecutionEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "parent_order_id", length = 36, nullable = false)
    private String parentOrderId;

    @Column(name = "child_order_id", length = 36)
    private String childOrderId;

    @Column(name = "exchange_id", length = 32, nullable = false)
    private String exchangeId;

    @Column(name = "trade_id", length = 128, nullable = false)
    private String tradeId;

    @Column(name = "price", precision = 24, scale = 8, nullable = false)
    private BigDecimal price;

    @Column(name = "quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal quantity;

    @Column(name = "fee", precision = 24, scale = 8, nullable = false)
    private BigDecimal fee;

    @Column(name = "fee_currency", length = 16, nullable = false)
    private String feeCurrency;

    @Column(name = "executed_at", nullable = false, updatable = false)
    private Instant executedAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (executedAt == null) {
            executedAt = Instant.now();
        }
    }

    public OmsExecutionEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getParentOrderId() { return parentOrderId; }
    public void setParentOrderId(String parentOrderId) { this.parentOrderId = parentOrderId; }

    public String getChildOrderId() { return childOrderId; }
    public void setChildOrderId(String childOrderId) { this.childOrderId = childOrderId; }

    public String getExchangeId() { return exchangeId; }
    public void setExchangeId(String exchangeId) { this.exchangeId = exchangeId; }

    public String getTradeId() { return tradeId; }
    public void setTradeId(String tradeId) { this.tradeId = tradeId; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getFee() { return fee; }
    public void setFee(BigDecimal fee) { this.fee = fee; }

    public String getFeeCurrency() { return feeCurrency; }
    public void setFeeCurrency(String feeCurrency) { this.feeCurrency = feeCurrency; }

    public Instant getExecutedAt() { return executedAt; }
    public void setExecutedAt(Instant executedAt) { this.executedAt = executedAt; }
}
