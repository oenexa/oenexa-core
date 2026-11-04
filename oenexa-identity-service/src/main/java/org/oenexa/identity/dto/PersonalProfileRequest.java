package org.oenexa.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record PersonalProfileRequest(
    @NotBlank(message = "Customer ID is required")
    String customerId,

    @NotBlank(message = "First name is required")
    String firstName,

    String middleName,

    @NotBlank(message = "Last name is required")
    String lastName,

    String fullLegalName,

    @NotNull(message = "Date of birth is required")
    LocalDate dateOfBirth,

    String gender,

    @NotBlank(message = "Nationality is required")
    String nationality,

    String dualNationality,
    String countryOfBirth,
    String cityOfBirth,
    String maritalStatus,
    String occupation,
    String employmentStatus,
    String taxResidency,

    @NotBlank(message = "Country of residence is required")
    String countryOfResidence,

    @NotBlank(message = "Email is required")
    String email,

    @NotBlank(message = "Phone is required")
    String phone
) {}
