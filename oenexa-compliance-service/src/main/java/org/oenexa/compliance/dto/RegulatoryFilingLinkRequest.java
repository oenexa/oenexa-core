package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record RegulatoryFilingLinkRequest(
        @NotBlank(message = "Case ID is required")
        String caseId,

        @NotBlank(message = "SAR / STR reference is required")
        String sarReference,

        String regulatoryAgency,
        String filingType,
        String filingStatus,
        String filingOfficer,
        String notes
) {
    public RegulatoryFilingLinkRequest(String caseId, String sarReference, String filingOfficer, String notes) {
        this(caseId, sarReference, "FINCEN", "SAR", "SUBMITTED", filingOfficer, notes);
    }
}
