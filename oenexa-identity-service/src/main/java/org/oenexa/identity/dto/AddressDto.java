package org.oenexa.identity.dto;

import java.time.LocalDateTime;

public record AddressDto(
    String addressId,
    String customerId,
    String addressLine1,
    String addressLine2,
    String postalCode,
    String city,
    String state,
    String country,
    String verificationStatus,
    LocalDateTime verifiedAt
) {}
