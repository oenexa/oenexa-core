package org.oenexa.identity.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank String firstName,
    @NotBlank String lastName,
    @Email @NotBlank String email,
    @NotBlank @Size(min = 8) String password,
    String phoneNumber
) {
    public RegisterRequest(String firstName, String lastName, String email, String password) {
        this(firstName, lastName, email, password, null);
    }
}
