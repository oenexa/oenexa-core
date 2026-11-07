package org.oenexa.settlement.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "exchange_settlement_obligations")
public class ExchangeObligationEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "exchange_id", length = 32, nullable = false)
    private String exchangeId;

    @Column(name = "currency", length = 16, nullable = false)
    private String currency;

    @Column(name = "net_obligation_amount", precision = 24, scale = 8, nullable = false)
    private BigDecimal netObligationAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private ObligationStatus status = ObligationStatus.OPEN;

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

    public ExchangeObligationEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getExchangeId() { return exchangeId; }
    public void setExchangeId(String exchangeId) { this.exchangeId = exchangeId; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getNetObligationAmount() { return netObligationAmount; }
    public void setNetObligationAmount(BigDecimal netObligationAmount) { this.netObligationAmount = netObligationAmount; }

    public ObligationStatus getStatus() { return status; }
    public void setStatus(ObligationStatus status) { this.status = status; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
