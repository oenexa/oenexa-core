package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record AddCaseNoteRequest(
        @NotBlank(message = "Case ID is required")
        String caseId,

        @NotBlank(message = "Officer ID is required")
        String officerId,

        @NotBlank(message = "Investigation notes cannot be empty")
        String notes
) {}
