package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;

@Entity
@Table(name = "aml_alerts")
@Getter
@Setter
@NoArgsConstructor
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

    @Column(name = "severity", length = 20)
    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "status", length = 30)
    private String status = "OPEN"; // OPEN, UNDER_REVIEW, REPORTED_SAR, DISMISSED

    @Column(name = "sar_filed")
    private boolean sarFiled = false;

    @Column(name = "sar_reference")
    private String sarReference;

    @Column(name = "narrative", length = 2048)
    private String narrative;
}
