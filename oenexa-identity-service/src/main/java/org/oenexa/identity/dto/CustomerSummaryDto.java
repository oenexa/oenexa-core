package org.oenexa.identity.dto;

import java.util.List;

public record CustomerSummaryDto(
    String customerId,
    PersonalProfileDto personalProfile,
    List<IdentityDto> identities,
    List<AddressDto> addresses,
    List<IdentityDocumentDto> documents,
    List<BiometricVerificationDto> biometricVerifications,
    int overallIdentityScore,
    String overallStatus
) {}
