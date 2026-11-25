package org.oenexa.securitysvc.service.impl;

import org.oenexa.common.util.CryptoUtils;
import org.oenexa.securitysvc.service.DeviceFingerprintService;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Deterministic SHA-256 device fingerprint normalization and risk scoring engine.
 */
@Service
public class DeviceFingerprintServiceImpl implements DeviceFingerprintService {

    @Override
    public String computeFingerprintHash(String deviceId, String userAgent, String ipAddress) {
        if (deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException("deviceId must not be blank");
        }
        String normalizedUa = userAgent == null ? "unknown" : userAgent.trim().toLowerCase(Locale.ROOT);
        String normalizedIp = ipAddress == null ? "unknown" : ipAddress.trim();
        return CryptoUtils.sha256(deviceId.trim() + "|" + normalizedUa + "|" + normalizedIp);
    }

    @Override
    public int evaluateDeviceRiskScore(String deviceId, String userAgent, boolean knownTrustedDevice) {
        if (deviceId == null || deviceId.isBlank()) {
            return 85;
        }
        int score = knownTrustedDevice ? 5 : 30;
        String uaLower = userAgent == null ? "" : userAgent.toLowerCase(Locale.ROOT);
        if (uaLower.isBlank() || uaLower.contains("curl") || uaLower.contains("headless") || uaLower.contains("emulator")) {
            score += 45;
        }
        String idLower = deviceId.toLowerCase(Locale.ROOT);
        if (idLower.contains("rooted") || idLower.contains("jailbreak")) {
            score += 40;
        }
        return Math.min(100, score);
    }
}
