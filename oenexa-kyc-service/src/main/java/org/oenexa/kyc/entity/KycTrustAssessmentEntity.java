package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

import java.util.UUID;

@Entity
@Table(name = "kyc_trust_assessments")
@Getter
@Setter
public class KycTrustAssessmentEntity extends AuditableEntity {

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "identity_quality_score")
    private int identityQualityScore;

    @Column(name = "historical_compliance_score")
    private int historicalComplianceScore;

    @Column(name = "behavioral_stability_score")
    private int behavioralStabilityScore;

    @Column(name = "verification_breadth_score")
    private int verificationBreadthScore;

    @Column(name = "biometric_confidence_score")
    private int biometricConfidenceScore;

    @Column(name = "total_trust_score", nullable = false)
    private int totalTrustScore;

    public KycTrustAssessmentEntity() {
        super();
    }
}
