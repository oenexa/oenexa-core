package org.oenexa.exchange.trading.entity;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.common.model.OrderSide;
import org.oenexa.exchange.common.model.OrderType;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "exchange_orders")
public class ExchangeOrderEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(name = "exchange_id", length = 32, nullable = false)
    private ExchangeId exchangeId;

    @Column(name = "exchange_order_id", length = 128)
    private String exchangeOrderId;

    @Column(name = "client_order_id", length = 128, nullable = false, unique = true)
    private String clientOrderId;

    @Column(name = "symbol", length = 32, nullable = false)
    private String symbol;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", length = 16, nullable = false)
    private OrderSide side;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", length = 32, nullable = false)
    private OrderType orderType;

    @Column(name = "price", precision = 24, scale = 8)
    private BigDecimal price;

    @Column(name = "quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal quantity;

    @Column(name = "executed_quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal executedQuantity = BigDecimal.ZERO;

    @Column(name = "cumulative_quote_qty", precision = 24, scale = 8, nullable = false)
    private BigDecimal cumulativeQuoteQty = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private ExchangeOrderStatus status = ExchangeOrderStatus.PENDING;

    @Column(name = "raw_response", columnDefinition = "TEXT")
    private String rawResponse;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        updatedAt = Instant.now();
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }

    public ExchangeOrderEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public ExchangeId getExchangeId() { return exchangeId; }
    public void setExchangeId(ExchangeId exchangeId) { this.exchangeId = exchangeId; }

    public String getExchangeOrderId() { return exchangeOrderId; }
    public void setExchangeOrderId(String exchangeOrderId) { this.exchangeOrderId = exchangeOrderId; }

    public String getClientOrderId() { return clientOrderId; }
    public void setClientOrderId(String clientOrderId) { this.clientOrderId = clientOrderId; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public OrderSide getSide() { return side; }
    public void setSide(OrderSide side) { this.side = side; }

    public OrderType getOrderType() { return orderType; }
    public void setOrderType(OrderType orderType) { this.orderType = orderType; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getExecutedQuantity() { return executedQuantity; }
    public void setExecutedQuantity(BigDecimal executedQuantity) { this.executedQuantity = executedQuantity; }

    public BigDecimal getCumulativeQuoteQty() { return cumulativeQuoteQty; }
    public void setCumulativeQuoteQty(BigDecimal cumulativeQuoteQty) { this.cumulativeQuoteQty = cumulativeQuoteQty; }

    public ExchangeOrderStatus getStatus() { return status; }
    public void setStatus(ExchangeOrderStatus status) { this.status = status; }

    public String getRawResponse() { return rawResponse; }
    public void setRawResponse(String rawResponse) { this.rawResponse = rawResponse; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
