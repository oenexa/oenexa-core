package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "compliance_cases")
@Getter
@Setter
@NoArgsConstructor
public class ComplianceCaseEntity extends AuditableEntity {

    @Column(name = "case_id", nullable = false, unique = true)
    private String caseId;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ComplianceCaseStatus status = ComplianceCaseStatus.OPEN;

    @Column(name = "assigned_officer")
    private String assignedOfficer;

    @Column(name = "priority", length = 20)
    private String priority = "MEDIUM"; // LOW, MEDIUM, HIGH, URGENT

    @Column(name = "reason", length = 1024)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision")
    private ComplianceDecision decision;

    @Column(name = "decision_notes", length = 2048)
    private String decisionNotes;

    @Column(name = "sar_reference")
    private String sarReference;

    @Column(name = "regulatory_agency", length = 50)
    private String regulatoryAgency;

    @Column(name = "filing_status", length = 50)
    private String filingStatus;

    @Column(name = "audit_signature", length = 256)
    private String auditSignature;
}
