package org.oenexa.compliance.dto;

import java.time.LocalDateTime;

public record DeviceIntelligenceDto(
    String deviceId,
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
    boolean locationSpoofingDetected,
    boolean impossibleTravelDetected,
    Double impossibleTravelSpeedKmh,
    boolean multiAccountingRisk,
    int associatedCustomerCount,
    int deviceTrustScore,
    String riskRating,
    String recommendation,
    String auditSignature,
    LocalDateTime recordedAt
) {
    // Backward-compatible 12-argument constructor
    public DeviceIntelligenceDto(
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
                false, // locationSpoofingDetected
                false, // impossibleTravelDetected
                0.0,   // impossibleTravelSpeedKmh
                false, // multiAccountingRisk
                1,     // associatedCustomerCount
                deviceTrustScore,
                (deviceTrustScore >= 800) ? "LOW" : (deviceTrustScore >= 600) ? "MEDIUM" : (deviceTrustScore >= 400) ? "HIGH" : "CRITICAL",
                (deviceTrustScore >= 800) ? "ALLOW" : (deviceTrustScore >= 600) ? "CHALLENGE_MFA" : (deviceTrustScore >= 400) ? "STEP_UP_BIOMETRIC" : "BLOCK",
                "SIG-DEFAULT",
                recordedAt
        );
    }
}
