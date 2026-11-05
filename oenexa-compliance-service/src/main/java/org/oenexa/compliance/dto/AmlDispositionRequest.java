package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record AmlDispositionRequest(
    @NotBlank(message = "Disposition status is required")
    String disposition,

    @NotBlank(message = "Officer ID is required")
    String officerId,

    @NotBlank(message = "Officer review notes are required")
    String officerNotes
) {}
