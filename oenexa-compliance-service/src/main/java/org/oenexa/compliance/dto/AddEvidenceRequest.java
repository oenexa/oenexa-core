package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record AddEvidenceRequest(
        @NotBlank(message = "Case ID is required")
        String caseId,

        @NotBlank(message = "File name is required")
        String fileName,

        @NotNull(message = "Evidence file type is required")
        EvidenceType fileType,

        @NotBlank(message = "SHA-256 hash is required for tamper-evident verification")
        String fileHashSha256,

        @PositiveOrZero(message = "File size must be positive or zero")
        long fileSizeBytes,

        @NotBlank(message = "Storage URI or vault path is required")
        String storageUri,

        @NotBlank(message = "Uploader officer ID is required")
        String uploaderOfficerId,

        String description
) {}
