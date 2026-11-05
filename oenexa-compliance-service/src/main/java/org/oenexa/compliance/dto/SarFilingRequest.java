package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record SarFilingRequest(
    @NotBlank(message = "Alert ID is required")
    String alertId,

    String reportingJurisdiction,
    String filingType,

    @NotBlank(message = "Subject name is required")
    String subjectName,

    String subjectTaxId,
    String subjectAddress,

    @NotBlank(message = "Summary narrative is required")
    String summaryNarrative,

    @NotBlank(message = "Officer ID is required")
    String officerId,

    String officerNotes
) {}
