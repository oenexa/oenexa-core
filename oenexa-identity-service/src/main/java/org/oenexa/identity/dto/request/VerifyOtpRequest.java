package org.oenexa.identity.dto.request;

public record VerifyOtpRequest(
        String email,
        String phone,
        String otp
) {
}
