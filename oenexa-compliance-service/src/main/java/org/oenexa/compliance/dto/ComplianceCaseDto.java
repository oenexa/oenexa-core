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
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
