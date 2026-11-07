package org.oenexa.portfolio.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "portfolio_lots", indexes = {
    @Index(name = "idx_lot_user_symbol", columnList = "user_id, symbol, purchased_at")
})
public class PortfolioLotEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId;

    @Column(name = "symbol", length = 32, nullable = false)
    private String symbol;

    @Column(name = "purchase_price_usd", precision = 24, scale = 8, nullable = false)
    private BigDecimal purchasePriceUsd;

    @Column(name = "original_quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal originalQuantity;

    @Column(name = "remaining_quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal remainingQuantity;

    @Column(name = "purchased_at", nullable = false)
    private Instant purchasedAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (purchasedAt == null) {
            purchasedAt = Instant.now();
        }
    }

    public PortfolioLotEntity() {}

    public PortfolioLotEntity(String userId, String symbol, BigDecimal purchasePriceUsd, BigDecimal quantity) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.symbol = symbol;
        this.purchasePriceUsd = purchasePriceUsd;
        this.originalQuantity = quantity;
        this.remainingQuantity = quantity;
        this.purchasedAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public BigDecimal getPurchasePriceUsd() { return purchasePriceUsd; }
    public void setPurchasePriceUsd(BigDecimal purchasePriceUsd) { this.purchasePriceUsd = purchasePriceUsd; }

    public BigDecimal getOriginalQuantity() { return originalQuantity; }
    public void setOriginalQuantity(BigDecimal originalQuantity) { this.originalQuantity = originalQuantity; }

    public BigDecimal getRemainingQuantity() { return remainingQuantity; }
    public void setRemainingQuantity(BigDecimal remainingQuantity) { this.remainingQuantity = remainingQuantity; }

    public Instant getPurchasedAt() { return purchasedAt; }
    public void setPurchasedAt(Instant purchasedAt) { this.purchasedAt = purchasedAt; }
}
