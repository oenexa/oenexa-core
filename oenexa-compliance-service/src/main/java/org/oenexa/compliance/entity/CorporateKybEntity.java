package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "corporate_kyb")
@Getter
@Setter
@NoArgsConstructor
public class CorporateKybEntity extends AuditableEntity {

    @Column(name = "business_id", nullable = false, unique = true)
    private String businessId;

    @Column(name = "company_registration_number", nullable = false)
    private String companyRegistrationNumber;

    @Column(name = "legal_name", nullable = false)
    private String legalName;

    @Column(name = "jurisdiction", nullable = false, length = 10)
    private String jurisdiction;

    @Column(name = "registration_verified")
    private boolean registrationVerified = false;

    @Column(name = "ubo_identified")
    private boolean uboIdentified = false;

    @Column(name = "directors_verified")
    private boolean directorsVerified = false;

    @Column(name = "ubo_details", length = 4096)
    private String uboDetails; // JSON or serialized tree of ownership > 25%

    @Column(name = "corporate_risk_rating", length = 30)
    private String corporateRiskRating = "LOW";

    @Enumerated(EnumType.STRING)
    @Column(name = "decision")
    private ComplianceDecision decision = ComplianceDecision.PENDING_REVIEW;
}
