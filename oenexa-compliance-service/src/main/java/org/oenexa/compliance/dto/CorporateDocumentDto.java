package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record CorporateDocumentDto(
    String documentId,

    @NotBlank(message = "Business ID is required")
    String businessId,

    @NotBlank(message = "Document type is required")
    String documentType,

    @NotBlank(message = "Document reference is required")
    String documentReference,

    String fileName,
    String issuingAuthority,
    String issuingCountry,
    String issueDate,
    String expiryDate,
    String verificationStatus,
    String rejectionReason
) {
    public CorporateDocumentDto(
            String documentId,
            String businessId,
            String documentType,
            String documentReference,
            String issuingAuthority,
            String issuingCountry
    ) {
        this(documentId, businessId, documentType, documentReference, documentType + ".pdf", issuingAuthority, issuingCountry, null, null, "VERIFIED", null);
    }
}
