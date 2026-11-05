package org.oenexa.identity.service;

import org.oenexa.identity.dto.BiometricVerificationDto;
import org.oenexa.identity.dto.BiometricVerificationDtoRequest;

import java.util.List;

public interface BiometricVerificationService {
    BiometricVerificationDto verifyBiometrics(BiometricVerificationDtoRequest request);
    List<BiometricVerificationDto> getVerificationsByCustomer(String customerId);
}
