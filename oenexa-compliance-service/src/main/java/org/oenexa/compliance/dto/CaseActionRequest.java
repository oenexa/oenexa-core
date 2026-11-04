package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.constant.ComplianceDecision;

public record CaseActionRequest(
    @NotBlank(message = "Case ID is required")
    String caseId,

    @NotNull(message = "Target status is required")
    ComplianceCaseStatus targetStatus,

    String assignedOfficer,
    ComplianceDecision decision,
    String decisionNotes,
    String sarReference
) {}
