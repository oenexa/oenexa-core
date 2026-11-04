package org.oenexa.securitysvc.service;

import org.oenexa.securitysvc.dto.*;

import java.util.List;

public interface SecurityVaultService {

    SecretKeyResponse rotateSecret(RotateSecretRequest request);

    SecretKeyResponse getActiveSecret(String keyName);

    List<SecretKeyResponse> getSecretHistory(String keyName);

    ValidateHmacResponse validateHmac(ValidateHmacRequest request);

    CryptoAuthorizationResponse authorize(AuthorizeRequest request);

    String computeHmac(String key, String payload, String algorithm);
}
