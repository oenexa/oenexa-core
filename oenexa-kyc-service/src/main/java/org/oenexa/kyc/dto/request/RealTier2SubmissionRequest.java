package org.oenexa.kyc.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record RealTier2SubmissionRequest(
        @NotBlank(message = "ID document type is required")
        String idType,

        @NotBlank(message = "Document number is required")
        String documentNumber,

        @NotBlank(message = "Issuing country is required")
        String issuingCountry,

        @NotNull(message = "Document expiration date is required")
        LocalDate expirationDate,

        @NotBlank(message = "Front document image or base64 is required")
        String frontImageUrl,

        String backImageUrl,

        @NotBlank(message = "Selfie image or base64 is required")
        String selfieImageUrl,

        Integer livenessScore,

        Integer faceMatchScore,

        String mrzData
) {}
