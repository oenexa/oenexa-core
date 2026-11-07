package org.oenexa.oms.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "oms_orders")
public class OmsOrderEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "client_order_id", length = 128, nullable = false, unique = true)
    private String clientOrderId;

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId;

    @Column(name = "symbol", length = 32, nullable = false)
    private String symbol;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", length = 16, nullable = false)
    private OrderSide side;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", length = 32, nullable = false)
    private OrderType orderType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private OmsOrderStatus status = OmsOrderStatus.PENDING;

    @Column(name = "price", precision = 24, scale = 8)
    private BigDecimal price;

    @Column(name = "stop_price", precision = 24, scale = 8)
    private BigDecimal stopPrice;

    @Column(name = "quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal quantity;

    @Column(name = "executed_quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal executedQuantity = BigDecimal.ZERO;

    @Column(name = "remaining_quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal remainingQuantity;

    @Column(name = "executed_vwap", precision = 24, scale = 8)
    private BigDecimal executedVwap;

    @Column(name = "total_fees", precision = 24, scale = 8, nullable = false)
    private BigDecimal totalFees = BigDecimal.ZERO;

    @Column(name = "locked_amount", precision = 24, scale = 8, nullable = false)
    private BigDecimal lockedAmount = BigDecimal.ZERO;

    @Column(name = "locked_currency", length = 16, nullable = false)
    private String lockedCurrency;

    @Column(name = "iceberg_visible_qty", precision = 24, scale = 8)
    private BigDecimal icebergVisibleQty;

    @Column(name = "oco_linked_order_id", length = 36)
    private String ocoLinkedOrderId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (remainingQuantity == null) {
            remainingQuantity = quantity;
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

    public OmsOrderEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getClientOrderId() { return clientOrderId; }
    public void setClientOrderId(String clientOrderId) { this.clientOrderId = clientOrderId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public OrderSide getSide() { return side; }
    public void setSide(OrderSide side) { this.side = side; }

    public OrderType getOrderType() { return orderType; }
    public void setOrderType(OrderType orderType) { this.orderType = orderType; }

    public OmsOrderStatus getStatus() { return status; }
    public void setStatus(OmsOrderStatus status) { this.status = status; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getStopPrice() { return stopPrice; }
    public void setStopPrice(BigDecimal stopPrice) { this.stopPrice = stopPrice; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getExecutedQuantity() { return executedQuantity; }
    public void setExecutedQuantity(BigDecimal executedQuantity) { this.executedQuantity = executedQuantity; }

    public BigDecimal getRemainingQuantity() { return remainingQuantity; }
    public void setRemainingQuantity(BigDecimal remainingQuantity) { this.remainingQuantity = remainingQuantity; }

    public BigDecimal getExecutedVwap() { return executedVwap; }
    public void setExecutedVwap(BigDecimal executedVwap) { this.executedVwap = executedVwap; }

    public BigDecimal getTotalFees() { return totalFees; }
    public void setTotalFees(BigDecimal totalFees) { this.totalFees = totalFees; }

    public BigDecimal getLockedAmount() { return lockedAmount; }
    public void setLockedAmount(BigDecimal lockedAmount) { this.lockedAmount = lockedAmount; }

    public String getLockedCurrency() { return lockedCurrency; }
    public void setLockedCurrency(String lockedCurrency) { this.lockedCurrency = lockedCurrency; }

    public BigDecimal getIcebergVisibleQty() { return icebergVisibleQty; }
    public void setIcebergVisibleQty(BigDecimal icebergVisibleQty) { this.icebergVisibleQty = icebergVisibleQty; }

    public String getOcoLinkedOrderId() { return ocoLinkedOrderId; }
    public void setOcoLinkedOrderId(String ocoLinkedOrderId) { this.ocoLinkedOrderId = ocoLinkedOrderId; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
