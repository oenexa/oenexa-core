package org.oenexa.kyc.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record RealTier1SubmissionRequest(
        @NotBlank(message = "First name is required")
        String firstName,

        @NotBlank(message = "Last name is required")
        String lastName,

        String fullLegalName,

        @NotNull(message = "Date of birth is required")
        LocalDate dateOfBirth,

        String gender,

        @NotBlank(message = "Nationality is required")
        String nationality,

        @NotBlank(message = "Residential address is required")
        String residentialAddress,

        @NotBlank(message = "City is required")
        String city,

        String state,

        @NotBlank(message = "Postal code is required")
        String postalCode,

        @NotBlank(message = "Country is required")
        String country,

        @NotBlank(message = "ID or Tax Number is required")
        String idNumber,

        String taxId
) {}
