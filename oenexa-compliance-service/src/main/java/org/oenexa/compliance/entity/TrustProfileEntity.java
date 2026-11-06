package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "trust_profiles")
@Getter
@Setter
@NoArgsConstructor
public class TrustProfileEntity extends AuditableEntity {

    @Column(name = "customer_id", nullable = false, unique = true)
    private String customerId;

    @Column(name = "trust_score", nullable = false)
    private int trustScore = 500;

    @Enumerated(EnumType.STRING)
    @Column(name = "trust_tier", nullable = false)
    private TrustTier trustTier = TrustTier.MEDIUM_RISK;

    @Column(name = "identity_score")
    private int identityScore = 500;

    @Column(name = "device_score")
    private int deviceScore = 500;

    @Column(name = "fraud_score")
    private int fraudScore = 100;

    @Column(name = "risk_score")
    private int riskScore = 100;

    @Column(name = "aml_score")
    private int amlScore = 50;

    @Column(name = "behavioral_score")
    private int behavioralScore = 500;

    @Column(name = "compliance_score")
    private int complianceScore = 500;

    @Column(name = "blockchain_risk_score")
    private int blockchainRiskScore = 0;

    @Column(name = "kyb_score")
    private int kybScore = 1000;

    @Column(name = "account_vintage_days")
    private int accountVintageDays = 30;

    @Column(name = "audit_signature", length = 128)
    private String auditSignature;
}
