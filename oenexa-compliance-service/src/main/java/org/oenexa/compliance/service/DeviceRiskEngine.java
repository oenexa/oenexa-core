package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class DeviceRiskEngine {

    public record DeviceRiskAssessment(
            int trustScore,
            String riskRating,
            String recommendation,
            boolean tamperingDetected,
            boolean networkRiskDetected,
            boolean impossibleTravelDetected,
            boolean locationSpoofingDetected,
            boolean multiAccountingRisk,
            List<String> riskReasons
    ) {}

    public DeviceRiskAssessment evaluate(
            DeviceTelemetryRequest request,
            boolean impossibleTravel,
            boolean locationSpoofed,
            int associatedCustomerCount
    ) {
        int score = 1000;
        List<String> reasons = new ArrayList<>();

        boolean tampering = false;
        boolean networkRisk = false;
        boolean multiAccount = associatedCustomerCount >= 3;

        // 1. Device Tampering Checks
        if (request.isEmulator()) {
            score -= 300;
            tampering = true;
            reasons.add("Virtual emulator or simulator environment detected");
        }
        if (request.isRootedOrJailbroken()) {
            score -= 300;
            tampering = true;
            reasons.add("Privilege escalation (root/jailbreak) detected on operating system");
        }
        if (request.isDebuggerAttached()) {
            score -= 350;
            tampering = true;
            reasons.add("Active debugger attached to application process");
        }
        if (request.isHookingDetected()) {
            score -= 350;
            tampering = true;
            reasons.add("Dynamic instrumentation or API hooking framework (Frida/Xposed) detected");
        }

        // 2. Network Intelligence Checks
        if (request.isTor()) {
            score -= 350;
            networkRisk = true;
            reasons.add("Connection originating from known TOR exit node");
        }
        if (request.isAutomation()) {
            score -= 300;
            networkRisk = true;
            reasons.add("Headless browser or automated bot execution detected");
        }
        if (request.isDatacenterIp()) {
            score -= 200;
            networkRisk = true;
            reasons.add("IP address belongs to commercial cloud/hosting datacenter");
        }
        if (request.isProxyOrVpn()) {
            score -= 150;
            networkRisk = true;
            reasons.add("Anonymous proxy or commercial VPN gateway detected");
        }

        // 3. Geolocation & Travel Checks
        if (impossibleTravel) {
            score -= 400;
            reasons.add("Impossible travel velocity exceeded physical airliner limits (>800 km/h)");
        }
        if (locationSpoofed) {
            score -= 250;
            reasons.add("Location spoofing or severe discrepancy between GPS and IP geolocation");
        }

        // 4. Multi-Accounting Risk
        if (associatedCustomerCount >= 4) {
            score -= 500;
            reasons.add("Critical multi-accounting syndication: Device fingerprint linked to " + associatedCustomerCount + " accounts");
        } else if (associatedCustomerCount == 3) {
            score -= 250;
            reasons.add("Multi-accounting detected: Device fingerprint shared by 3 accounts");
        } else if (associatedCustomerCount == 2) {
            score -= 100;
            reasons.add("Dual-account device sharing detected");
        }

        int finalScore = Math.max(0, Math.min(1000, score));

        // 5. Determine Risk Rating
        String rating;
        if (finalScore >= 800) {
            rating = "LOW";
        } else if (finalScore >= 600) {
            rating = "MEDIUM";
        } else if (finalScore >= 400) {
            rating = "HIGH";
        } else {
            rating = "CRITICAL";
        }

        // 6. Determine Recommendation Policy
        String recommendation;
        if (finalScore < 400 || request.isHookingDetected() || request.isDebuggerAttached()) {
            recommendation = "BLOCK";
        } else if (finalScore < 600 || impossibleTravel || request.isTor() || request.isAutomation()) {
            recommendation = "STEP_UP_BIOMETRIC";
        } else if (finalScore < 800 || request.isProxyOrVpn() || request.isDatacenterIp() || associatedCustomerCount >= 2) {
            recommendation = "CHALLENGE_MFA";
        } else {
            recommendation = "ALLOW";
        }

        if (reasons.isEmpty()) {
            reasons.add("Clean device telemetry with zero security anomalies");
        }

        return new DeviceRiskAssessment(
                finalScore,
                rating,
                recommendation,
                tampering,
                networkRisk,
                impossibleTravel,
                locationSpoofed,
                multiAccount,
                reasons
        );
    }
}
