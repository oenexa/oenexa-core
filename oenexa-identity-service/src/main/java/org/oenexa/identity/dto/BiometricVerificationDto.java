package org.oenexa.identity.dto;

import java.time.LocalDateTime;

public record BiometricVerificationDto(
    String verificationId,
    String customerId,
    boolean faceDetected,
    boolean passiveLivenessPassed,
    boolean activeLivenessPassed,
    int livenessScore,
    boolean deepfakeDetected,
    boolean antiSpoofingPassed,
    int faceMatchScore,
    boolean faceMatchSuccess,
    int confidenceScore,
    String status,
    LocalDateTime createdAt
) {}
