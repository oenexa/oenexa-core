package org.oenexa.securitysvc.service;

import org.oenexa.securitysvc.entity.RiskScoreEntity;

/**
 * Correlates security telemetry and escalates high-risk activity into compliance investigations.
 */
public interface ThreatAnalysisService {

    RiskScoreEntity assessUserThreatLevel(String userId, String deviceId, String userAgent, boolean knownTrustedDevice);
}
