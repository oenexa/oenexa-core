package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "kyc_decisions")
@Getter
@Setter
public class KycDecisionEntity extends AuditableEntity {

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private KycDecisionType decision;

    @Column(name = "decision_reason_code", nullable = false)
    private String decisionReasonCode;

    @Column(name = "risk_factor_breakdown", columnDefinition = "TEXT")
    private String riskFactorBreakdown;

    @Column(name = "compliance_policy_version", nullable = false)
    private String compliancePolicyVersion;

    @Column(name = "audit_identifier", nullable = false)
    private String auditIdentifier;

    @Column(name = "decision_timestamp", nullable = false)
    private Instant decisionTimestamp;

    public KycDecisionEntity() {
        super();
    }
}
