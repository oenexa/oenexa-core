package org.oenexa.identity.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record PersonalProfileDto(
    String customerId,
    String firstName,
    String middleName,
    String lastName,
    String fullLegalName,
    LocalDate dateOfBirth,
    String gender,
    String nationality,
    String dualNationality,
    String countryOfBirth,
    String cityOfBirth,
    String maritalStatus,
    String occupation,
    String employmentStatus,
    String taxResidency,
    String countryOfResidence,
    String email,
    String phone,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
