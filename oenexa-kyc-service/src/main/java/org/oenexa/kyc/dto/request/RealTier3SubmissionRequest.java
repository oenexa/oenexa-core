package org.oenexa.kyc.dto.request;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;

public record RealTier3SubmissionRequest(
        @NotBlank(message = "Address proof document type is required")
        String addressProofType,

        @NotBlank(message = "Document proof URL or base64 is required")
        String proofDocumentUrl,

        LocalDate billingDate,

        String addressLine
) {}
