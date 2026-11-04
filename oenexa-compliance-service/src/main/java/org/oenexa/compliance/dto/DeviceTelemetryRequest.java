package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record DeviceTelemetryRequest(
    @NotBlank(message = "Device ID is required")
    String deviceId,

    @NotBlank(message = "Customer ID is required")
    String customerId,

    String deviceFingerprint,
    String browserFingerprint,
    String os,
    boolean isEmulator,
    boolean isRootedOrJailbroken,
    boolean isProxyOrVpn,
    boolean isTor,
    boolean isAutomation
) {}
