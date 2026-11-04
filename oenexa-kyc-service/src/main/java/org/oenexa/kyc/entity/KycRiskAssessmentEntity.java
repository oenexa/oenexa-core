package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

import java.util.UUID;

@Entity
@Table(name = "kyc_risk_assessments")
@Getter
@Setter
public class KycRiskAssessmentEntity extends AuditableEntity {

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "jurisdiction_risk_score")
    private int jurisdictionRiskScore;

    @Column(name = "product_risk_score")
    private int productRiskScore;

    @Column(name = "channel_risk_score")
    private int channelRiskScore;

    @Column(name = "transaction_velocity_risk_score")
    private int transactionVelocityRiskScore;

    @Column(name = "anonymity_risk_score")
    private int anonymityRiskScore;

    @Column(name = "pep_risk_score")
    private int pepRiskScore;

    @Column(name = "sanctions_risk_score")
    private int sanctionsRiskScore;

    @Column(name = "total_risk_score", nullable = false)
    private int totalRiskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_band", nullable = false)
    private RiskBand riskBand;

    public KycRiskAssessmentEntity() {
        super();
    }
}
