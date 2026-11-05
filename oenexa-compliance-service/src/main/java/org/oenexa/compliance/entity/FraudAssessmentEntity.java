package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.constant.FraudType;
import org.oenexa.common.entity.AuditableEntity;
import org.oenexa.compliance.dto.FraudAction;
import org.oenexa.compliance.dto.FraudRiskTier;

@Entity
@Table(name = "fraud_assessments")
@Getter
@Setter
@NoArgsConstructor
public class FraudAssessmentEntity extends AuditableEntity {

    @Column(name = "assessment_id", nullable = false, unique = true)
    private String assessmentId;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "fraud_score", nullable = false)
    private int fraudScore = 0; // 0-1000

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_tier", nullable = false)
    private FraudRiskTier riskTier = FraudRiskTier.LOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false)
    private FraudAction action = FraudAction.ALLOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "fraud_type")
    private FraudType fraudType;

    @Column(name = "is_synthetic_identity")
    private boolean isSyntheticIdentity = false;

    @Column(name = "is_deepfake")
    private boolean isDeepfake = false;

    @Column(name = "is_bot")
    private boolean isBot = false;

    @Column(name = "is_account_takeover")
    private boolean isAccountTakeover = false;

    @Column(name = "is_carding_velocity")
    private boolean isCardingVelocity = false;

    @Column(name = "is_transaction_anomaly")
    private boolean isTransactionAnomaly = false;

    @Column(name = "flagged_signals", length = 2048)
    private String flaggedSignals;

    @Column(name = "signal_breakdown", length = 4096)
    private String signalBreakdown;

    @Column(name = "recommended_action", length = 50)
    private String recommendedAction; // ALLOW, STEP_UP_MFA, REJECT, FREEZE

    @Column(name = "audit_signature", length = 256)
    private String auditSignature;
}
