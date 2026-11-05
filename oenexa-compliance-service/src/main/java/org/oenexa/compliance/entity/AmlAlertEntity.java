package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "aml_alerts")
public class AmlAlertEntity extends AuditableEntity {

    @Column(name = "alert_id", nullable = false, unique = true)
    private String alertId;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "pattern_type", nullable = false)
    private AmlPatternType patternType;

    @Column(name = "amount", precision = 24, scale = 8)
    private BigDecimal amount;

    @Column(name = "currency", length = 12)
    private String currency;

    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "counterparty_id")
    private String counterpartyId;

    @Column(name = "counterparty_jurisdiction", length = 10)
    private String counterpartyJurisdiction;

    @Column(name = "severity", length = 20)
    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "status", length = 30)
    private String status = "OPEN"; // OPEN, UNDER_REVIEW, ESCALATED, DISMISSED_FALSE_POSITIVE, REPORTED_SAR

    @Column(name = "sar_filed")
    private boolean sarFiled = false;

    @Column(name = "sar_reference")
    private String sarReference;

    @Column(name = "risk_score")
    private int riskScore = 0;

    @Column(name = "audit_signature", length = 256)
    private String auditSignature;

    @Column(name = "narrative", length = 4096)
    private String narrative;

    public AmlAlertEntity() {
        super();
        setCreatedAt(LocalDateTime.now());
        setUpdatedAt(LocalDateTime.now());
    }

    public String getAlertId() { return alertId; }
    public void setAlertId(String alertId) { this.alertId = alertId; }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public AmlPatternType getPatternType() { return patternType; }
    public void setPatternType(AmlPatternType patternType) { this.patternType = patternType; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public String getCounterpartyId() { return counterpartyId; }
    public void setCounterpartyId(String counterpartyId) { this.counterpartyId = counterpartyId; }

    public String getCounterpartyJurisdiction() { return counterpartyJurisdiction; }
    public void setCounterpartyJurisdiction(String counterpartyJurisdiction) { this.counterpartyJurisdiction = counterpartyJurisdiction; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isSarFiled() { return sarFiled; }
    public void setSarFiled(boolean sarFiled) { this.sarFiled = sarFiled; }

    public String getSarReference() { return sarReference; }
    public void setSarReference(String sarReference) { this.sarReference = sarReference; }

    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }

    public String getAuditSignature() { return auditSignature; }
    public void setAuditSignature(String auditSignature) { this.auditSignature = auditSignature; }

    public String getNarrative() { return narrative; }
    public void setNarrative(String narrative) { this.narrative = narrative; }
}
