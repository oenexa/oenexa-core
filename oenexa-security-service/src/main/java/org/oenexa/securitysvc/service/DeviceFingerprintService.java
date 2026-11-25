package org.oenexa.securitysvc.service;

/**
 * Normalizes device telemetry and computes deterministic hardware/browser fingerprint risk scores.
 */
public interface DeviceFingerprintService {

    String computeFingerprintHash(String deviceId, String userAgent, String ipAddress);

    int evaluateDeviceRiskScore(String deviceId, String userAgent, boolean knownTrustedDevice);
}
