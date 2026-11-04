package org.oenexa.compliance.dto;

import java.time.LocalDateTime;

public record DeviceIntelligenceDto(
    String deviceId,
    String customerId,
    String deviceFingerprint,
    String browserFingerprint,
    String os,
    boolean isEmulator,
    boolean isRootedOrJailbroken,
    boolean isProxyOrVpn,
    boolean isTor,
    boolean isAutomation,
    int deviceTrustScore,
    LocalDateTime recordedAt
) {}
