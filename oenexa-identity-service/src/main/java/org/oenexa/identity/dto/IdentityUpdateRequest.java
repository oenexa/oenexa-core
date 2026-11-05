package org.oenexa.identity.dto;

import org.oenexa.common.constant.IdentityStatus;
import org.oenexa.common.constant.IdentityType;

public record IdentityUpdateRequest(
    String identityNumber,
    IdentityType identityType,
    String countryCode,
    IdentityStatus identityStatus
) {}
