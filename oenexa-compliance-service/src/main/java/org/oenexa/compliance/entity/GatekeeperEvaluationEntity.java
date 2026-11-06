package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.KycVerificationLevel;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;

@Entity
@Table(name = "gatekeeper_evaluations")
@Getter
@Setter
@NoArgsConstructor
public class GatekeeperEvaluationEntity extends AuditableEntity {

    @Column(name = "evaluation_id", nullable = false, unique = true, length = 64)
    private String evaluationId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "correlation_id", nullable = false, length = 64)
    private String correlationId;

    @Column(name = "financial_action", nullable = false, length = 64)
    private String financialAction;

    @Column(name = "amount", precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "currency", length = 16)
    private String currency;

    @Column(name = "wallet_address", length = 128)
    private String walletAddress;

    @Column(name = "network", length = 32)
    private String network;

    @Column(name = "device_id", length = 64)
    private String deviceId;

    @Column(name = "approved", nullable = false)
    private boolean approved;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 32)
    private ComplianceDecision decision;

    @Column(name = "trust_score", nullable = false)
    private int trustScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "trust_tier", nullable = false, length = 32)
    private TrustTier trustTier;

    @Enumerated(EnumType.STRING)
    @Column(name = "kyc_level", nullable = false, length = 32)
    private KycVerificationLevel kycLevel;

    @Column(name = "sanctions_screening_passed", nullable = false)
    private boolean sanctionsScreeningPassed;

    @Column(name = "pep_screening_passed", nullable = false)
    private boolean pepScreeningPassed;

    @Column(name = "fraud_score", nullable = false)
    private int fraudScore;

    @Column(name = "aml_risk_score", nullable = false)
    private int amlRiskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "blockchain_risk", nullable = false, length = 32)
    private BlockchainRiskCategory blockchainRisk;

    @Column(name = "violations", length = 2048)
    private String violations;

    @Column(name = "audit_signature", nullable = false, length = 128)
    private String auditSignature;
}
