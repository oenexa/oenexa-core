package org.oenexa.compliance.dto;

import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.constant.ComplianceDecision;

import java.time.LocalDateTime;

public record ComplianceCaseDto(
    String caseId,
    String customerId,
    ComplianceCaseStatus status,
    String assignedOfficer,
    String priority,
    String reason,
    ComplianceDecision decision,
    String decisionNotes,
    String sarReference,
    String regulatoryAgency,
    String filingStatus,
    String auditSignature,
    int evidenceCount,
    int timelineCount,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {
    public ComplianceCaseDto(
        String caseId,
        String customerId,
        ComplianceCaseStatus status,
        String assignedOfficer,
        String priority,
        String reason,
        ComplianceDecision decision,
        String decisionNotes,
        String sarReference,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
    ) {
        this(caseId, customerId, status, assignedOfficer, priority, reason, decision, decisionNotes,
             sarReference, "FINCEN", "N/A", "SIG-DEFAULT", 0, 0, createdAt, updatedAt);
    }
}
