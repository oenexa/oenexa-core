package org.oenexa.oms.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "oms_child_orders")
public class OmsChildOrderEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "parent_order_id", length = 36, nullable = false)
    private String parentOrderId;

    @Column(name = "exchange_id", length = 32, nullable = false)
    private String exchangeId;

    @Column(name = "external_order_id", length = 128)
    private String externalOrderId;

    @Column(name = "allocated_quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal allocatedQuantity;

    @Column(name = "executed_quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal executedQuantity = BigDecimal.ZERO;

    @Column(name = "price", precision = 24, scale = 8, nullable = false)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private OmsOrderStatus status = OmsOrderStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public OmsChildOrderEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getParentOrderId() { return parentOrderId; }
    public void setParentOrderId(String parentOrderId) { this.parentOrderId = parentOrderId; }

    public String getExchangeId() { return exchangeId; }
    public void setExchangeId(String exchangeId) { this.exchangeId = exchangeId; }

    public String getExternalOrderId() { return externalOrderId; }
    public void setExternalOrderId(String externalOrderId) { this.externalOrderId = externalOrderId; }

    public BigDecimal getAllocatedQuantity() { return allocatedQuantity; }
    public void setAllocatedQuantity(BigDecimal allocatedQuantity) { this.allocatedQuantity = allocatedQuantity; }

    public BigDecimal getExecutedQuantity() { return executedQuantity; }
    public void setExecutedQuantity(BigDecimal executedQuantity) { this.executedQuantity = executedQuantity; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public OmsOrderStatus getStatus() { return status; }
    public void setStatus(OmsOrderStatus status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
