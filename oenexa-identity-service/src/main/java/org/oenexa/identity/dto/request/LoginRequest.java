package org.oenexa.identity.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
    @Email @NotBlank String email,
    @NotBlank String password,
    String mfaCode,
    String deviceFingerprint,
    String ipAddress
) {
    public LoginRequest(String email, String password) {
        this(email, password, null, null, null);
    }
}
