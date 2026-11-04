package org.oenexa.identity.dto;

import org.oenexa.common.constant.IdentityType;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record IdentityDocumentDto(
    String documentId,
    String identityId,
    String customerId,
    IdentityType documentType,
    String documentNumber,
    String issuingCountry,
    LocalDate issueDate,
    LocalDate expirationDate,
    String documentStatus,
    String storageReference,
    String extractedName,
    LocalDate extractedDob,
    String extractedDocumentNumber,
    String extractedNationality,
    String extractedCountry,
    LocalDate extractedIssueDate,
    LocalDate extractedExpiryDate,
    String mrzData,
    int ocrConfidence,
    boolean checksumValid,
    boolean forgeryDetected,
    boolean manipulationDetected,
    int imageQualityScore,
    LocalDateTime createdAt
) {}
