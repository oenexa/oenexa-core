package org.oenexa.portfolio.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "portfolio_positions", uniqueConstraints = {
    @UniqueConstraint(name = "uk_pos_user_symbol", columnNames = {"user_id", "symbol"})
})
public class PortfolioPositionEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId;

    @Column(name = "symbol", length = 32, nullable = false)
    private String symbol;

    @Column(name = "total_quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal totalQuantity = BigDecimal.ZERO;

    @Column(name = "average_entry_price_usd", precision = 24, scale = 8, nullable = false)
    private BigDecimal averageEntryPriceUsd = BigDecimal.ZERO;

    @Column(name = "total_cost_basis_usd", precision = 24, scale = 8, nullable = false)
    private BigDecimal totalCostBasisUsd = BigDecimal.ZERO;

    @Column(name = "realized_pnl_usd", precision = 24, scale = 8, nullable = false)
    private BigDecimal realizedPnlUsd = BigDecimal.ZERO;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        updatedAt = Instant.now();
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }

    public PortfolioPositionEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public BigDecimal getTotalQuantity() { return totalQuantity; }
    public void setTotalQuantity(BigDecimal totalQuantity) { this.totalQuantity = totalQuantity; }

    public BigDecimal getAverageEntryPriceUsd() { return averageEntryPriceUsd; }
    public void setAverageEntryPriceUsd(BigDecimal averageEntryPriceUsd) { this.averageEntryPriceUsd = averageEntryPriceUsd; }

    public BigDecimal getTotalCostBasisUsd() { return totalCostBasisUsd; }
    public void setTotalCostBasisUsd(BigDecimal totalCostBasisUsd) { this.totalCostBasisUsd = totalCostBasisUsd; }

    public BigDecimal getRealizedPnlUsd() { return realizedPnlUsd; }
    public void setRealizedPnlUsd(BigDecimal realizedPnlUsd) { this.realizedPnlUsd = realizedPnlUsd; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
