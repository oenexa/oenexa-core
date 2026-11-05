package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "aml_transaction_snapshots")
public class AmlTransactionSnapshotEntity extends AuditableEntity {

    @Column(name = "snapshot_id", nullable = false, unique = true)
    private String snapshotId;

    @Column(name = "transaction_id", nullable = false)
    private String transactionId;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(name = "counterparty_id")
    private String counterpartyId;

    @Column(name = "counterparty_jurisdiction", length = 10)
    private String counterpartyJurisdiction;

    @Column(name = "amount", precision = 24, scale = 8, nullable = false)
    private BigDecimal amount;

    @Column(name = "currency", length = 12, nullable = false)
    private String currency;

    @Column(name = "transaction_type", length = 32, nullable = false)
    private String transactionType; // DEPOSIT, WITHDRAWAL, TRANSFER, PAYMENT, TRADE

    @Column(name = "transaction_timestamp", nullable = false)
    private LocalDateTime transactionTimestamp;

    public AmlTransactionSnapshotEntity() {
        super();
    }

    public String getSnapshotId() { return snapshotId; }
    public void setSnapshotId(String snapshotId) { this.snapshotId = snapshotId; }

    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public String getCounterpartyId() { return counterpartyId; }
    public void setCounterpartyId(String counterpartyId) { this.counterpartyId = counterpartyId; }

    public String getCounterpartyJurisdiction() { return counterpartyJurisdiction; }
    public void setCounterpartyJurisdiction(String counterpartyJurisdiction) { this.counterpartyJurisdiction = counterpartyJurisdiction; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }

    public LocalDateTime getTransactionTimestamp() { return transactionTimestamp; }
    public void setTransactionTimestamp(LocalDateTime transactionTimestamp) { this.transactionTimestamp = transactionTimestamp; }
}
