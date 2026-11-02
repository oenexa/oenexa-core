package org.oenexa.identity.dto.request;

public record VerifyMfaRequest(
        String userId,
        String code
) {
}
