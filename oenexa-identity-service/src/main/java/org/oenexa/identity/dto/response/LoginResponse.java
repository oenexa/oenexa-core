package org.oenexa.identity.dto.response;

public record LoginResponse(
    String accessToken,
    String refreshToken,
    String tokenType,
    long expiresIn,
    Boolean mfaRequired,
    String mfaToken
) {
    public LoginResponse(String accessToken, String refreshToken, String tokenType, long expiresIn) {
        this(accessToken, refreshToken, tokenType, expiresIn, false, null);
    }
}
