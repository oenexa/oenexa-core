package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record DeviceTelemetryRequest(
    @NotBlank(message = "Device ID is required")
    String deviceId,

    @NotBlank(message = "Customer ID is required")
    String customerId,

    String deviceFingerprint,
    String browserFingerprint,
    String canvasHash,
    String webglHash,
    String audioHash,
    String os,
    String browserName,
    String browserVersion,
    String deviceModel,
    String screenResolution,

    boolean isEmulator,
    boolean isRootedOrJailbroken,
    boolean isDebuggerAttached,
    boolean isHookingDetected,

    String ipAddress,
    String ipCountry,
    String ipCity,
    String ipRegion,
    Double ipLatitude,
    Double ipLongitude,
    String isp,
    String asn,

    boolean isProxyOrVpn,
    boolean isTor,
    boolean isDatacenterIp,
    boolean isAutomation,

    Double gpsLatitude,
    Double gpsLongitude,
    Double gpsAccuracyMeters,
    boolean isMockLocation
) {
    // Backward-compatible 10-argument constructor
    public DeviceTelemetryRequest(
            String deviceId,
            String customerId,
            String deviceFingerprint,
            String browserFingerprint,
            String os,
            boolean isEmulator,
            boolean isRootedOrJailbroken,
            boolean isProxyOrVpn,
            boolean isTor,
            boolean isAutomation
    ) {
        this(
                deviceId,
                customerId,
                deviceFingerprint,
                browserFingerprint,
                null, // canvasHash
                null, // webglHash
                null, // audioHash
                os,
                "Unknown Browser",
                "1.0",
                "Generic Device",
                "1920x1080",
                isEmulator,
                isRootedOrJailbroken,
                false, // isDebuggerAttached
                false, // isHookingDetected
                "127.0.0.1",
                "USA",
                "New York",
                "NY",
                40.7128,
                -74.0060,
                "Standard ISP",
                "AS12345",
                isProxyOrVpn,
                isTor,
                false, // isDatacenterIp
                isAutomation,
                null, // gpsLatitude
                null, // gpsLongitude
                null, // gpsAccuracyMeters
                false // isMockLocation
        );
    }
}
