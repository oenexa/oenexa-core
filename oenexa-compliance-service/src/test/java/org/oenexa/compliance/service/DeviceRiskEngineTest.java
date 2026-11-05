package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;

import static org.assertj.core.api.Assertions.assertThat;

class DeviceRiskEngineTest {

    private DeviceRiskEngine riskEngine;

    @BeforeEach
    void setUp() {
        riskEngine = new DeviceRiskEngine();
    }

    private DeviceTelemetryRequest createBaseRequest() {
        return new DeviceTelemetryRequest(
                "dev-1", "cust-1", "fp-hw", "fp-br", "macOS",
                false, false, false, false, false
        );
    }

    @Test
    @DisplayName("Given clean device telemetry, When evaluated, Then score is 1000, LOW, and ALLOW")
    void testEvaluate_CleanDevice() {
        DeviceTelemetryRequest req = createBaseRequest();
        DeviceRiskEngine.DeviceRiskAssessment res = riskEngine.evaluate(req, false, false, 1);

        assertThat(res.trustScore()).isEqualTo(1000);
        assertThat(res.riskRating()).isEqualTo("LOW");
        assertThat(res.recommendation()).isEqualTo("ALLOW");
        assertThat(res.tamperingDetected()).isFalse();
        assertThat(res.networkRiskDetected()).isFalse();
        assertThat(res.impossibleTravelDetected()).isFalse();
        assertThat(res.locationSpoofingDetected()).isFalse();
        assertThat(res.multiAccountingRisk()).isFalse();
        assertThat(res.riskReasons()).contains("Clean device telemetry with zero security anomalies");
    }

    @Test
    @DisplayName("Given emulator, root, debugger, and hooking flags, When evaluated, Then penalties apply and recommendation is BLOCK")
    void testEvaluate_TamperingPenalties() {
        // Emulator: 1000 - 300 = 700 (MEDIUM, CHALLENGE_MFA)
        DeviceTelemetryRequest emuReq = new DeviceTelemetryRequest(
                "d-emu", "c-1", "fp", "br", null, null, null, "Android", "Chrome", "120", "Pixel", "1080x1920",
                true, false, false, false,
                "1.1.1.1", "USA", "Dallas", "TX", 32.7, -96.7, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );
        DeviceRiskEngine.DeviceRiskAssessment emuRes = riskEngine.evaluate(emuReq, false, false, 1);
        assertThat(emuRes.trustScore()).isEqualTo(700);
        assertThat(emuRes.tamperingDetected()).isTrue();

        // Rooted: 1000 - 300 = 700
        DeviceTelemetryRequest rootReq = new DeviceTelemetryRequest(
                "d-root", "c-1", "fp", "br", null, null, null, "iOS", "Safari", "17", "iPhone", "1170x2532",
                false, true, false, false,
                "1.1.1.1", "USA", "Dallas", "TX", 32.7, -96.7, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );
        DeviceRiskEngine.DeviceRiskAssessment rootRes = riskEngine.evaluate(rootReq, false, false, 1);
        assertThat(rootRes.trustScore()).isEqualTo(700);
        assertThat(rootRes.tamperingDetected()).isTrue();

        // Debugger: 1000 - 350 = 650 (MEDIUM, but recommendation override to BLOCK)
        DeviceTelemetryRequest dbgReq = new DeviceTelemetryRequest(
                "d-dbg", "c-1", "fp", "br", null, null, null, "Windows", "Edge", "120", "PC", "1920x1080",
                false, false, true, false,
                "1.1.1.1", "USA", "Dallas", "TX", 32.7, -96.7, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );
        DeviceRiskEngine.DeviceRiskAssessment dbgRes = riskEngine.evaluate(dbgReq, false, false, 1);
        assertThat(dbgRes.trustScore()).isEqualTo(650);
        assertThat(dbgRes.recommendation()).isEqualTo("BLOCK");

        // Hooking: 1000 - 350 = 650 (MEDIUM, but recommendation override to BLOCK)
        DeviceTelemetryRequest hookReq = new DeviceTelemetryRequest(
                "d-hook", "c-1", "fp", "br", null, null, null, "Linux", "Firefox", "120", "PC", "1920x1080",
                false, false, false, true,
                "1.1.1.1", "USA", "Dallas", "TX", 32.7, -96.7, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );
        DeviceRiskEngine.DeviceRiskAssessment hookRes = riskEngine.evaluate(hookReq, false, false, 1);
        assertThat(hookRes.trustScore()).isEqualTo(650);
        assertThat(hookRes.recommendation()).isEqualTo("BLOCK");
    }

    @Test
    @DisplayName("Given network anomalies (TOR, Automation, Datacenter, Proxy), When evaluated, Then correct penalties and recommendations apply")
    void testEvaluate_NetworkAnomalies() {
        // TOR: 1000 - 350 = 650 (recommendation STEP_UP_BIOMETRIC)
        DeviceTelemetryRequest torReq = new DeviceTelemetryRequest(
                "d-tor", "c-1", "fp", "br", "Linux", false, false, false, true, false
        );
        DeviceRiskEngine.DeviceRiskAssessment torRes = riskEngine.evaluate(torReq, false, false, 1);
        assertThat(torRes.trustScore()).isEqualTo(650);
        assertThat(torRes.networkRiskDetected()).isTrue();
        assertThat(torRes.recommendation()).isEqualTo("STEP_UP_BIOMETRIC");

        // Automation: 1000 - 300 = 700 (recommendation STEP_UP_BIOMETRIC)
        DeviceTelemetryRequest autoReq = new DeviceTelemetryRequest(
                "d-auto", "c-1", "fp", "br", "Linux", false, false, false, false, true
        );
        DeviceRiskEngine.DeviceRiskAssessment autoRes = riskEngine.evaluate(autoReq, false, false, 1);
        assertThat(autoRes.trustScore()).isEqualTo(700);
        assertThat(autoRes.recommendation()).isEqualTo("STEP_UP_BIOMETRIC");

        // Datacenter IP: 1000 - 200 = 800 (recommendation CHALLENGE_MFA)
        DeviceTelemetryRequest dcReq = new DeviceTelemetryRequest(
                "d-dc", "c-1", "fp", "br", null, null, null, "Linux", "Chrome", "120", "Server", "1920x1080",
                false, false, false, false,
                "54.1.2.3", "USA", "Ashburn", "VA", 39.0, -77.4, "AWS", "AS16509",
                false, false, true, false, null, null, null, false
        );
        DeviceRiskEngine.DeviceRiskAssessment dcRes = riskEngine.evaluate(dcReq, false, false, 1);
        assertThat(dcRes.trustScore()).isEqualTo(800);
        assertThat(dcRes.recommendation()).isEqualTo("CHALLENGE_MFA");

        // Proxy/VPN: 1000 - 150 = 850 (recommendation CHALLENGE_MFA)
        DeviceTelemetryRequest vpnReq = new DeviceTelemetryRequest(
                "d-vpn", "c-1", "fp", "br", "macOS", false, false, true, false, false
        );
        DeviceRiskEngine.DeviceRiskAssessment vpnRes = riskEngine.evaluate(vpnReq, false, false, 1);
        assertThat(vpnRes.trustScore()).isEqualTo(850);
        assertThat(vpnRes.recommendation()).isEqualTo("CHALLENGE_MFA");
    }

    @Test
    @DisplayName("Given impossible travel and location spoofing, When evaluated, Then appropriate penalties apply")
    void testEvaluate_TravelAndSpoofing() {
        DeviceTelemetryRequest req = createBaseRequest();

        // Impossible travel: 1000 - 400 = 600 (MEDIUM, STEP_UP_BIOMETRIC)
        DeviceRiskEngine.DeviceRiskAssessment travelRes = riskEngine.evaluate(req, true, false, 1);
        assertThat(travelRes.trustScore()).isEqualTo(600);
        assertThat(travelRes.impossibleTravelDetected()).isTrue();
        assertThat(travelRes.recommendation()).isEqualTo("STEP_UP_BIOMETRIC");

        // Location spoofing: 1000 - 250 = 750 (MEDIUM, CHALLENGE_MFA)
        DeviceRiskEngine.DeviceRiskAssessment spoofRes = riskEngine.evaluate(req, false, true, 1);
        assertThat(spoofRes.trustScore()).isEqualTo(750);
        assertThat(spoofRes.locationSpoofingDetected()).isTrue();
        assertThat(spoofRes.recommendation()).isEqualTo("CHALLENGE_MFA");
    }

    @Test
    @DisplayName("Given multi-accounting tiers (2, 3, 4+ accounts), When evaluated, Then cascading penalties apply")
    void testEvaluate_MultiAccountingTiers() {
        DeviceTelemetryRequest req = createBaseRequest();

        // 2 accounts: 1000 - 100 = 900 (LOW, CHALLENGE_MFA)
        DeviceRiskEngine.DeviceRiskAssessment res2 = riskEngine.evaluate(req, false, false, 2);
        assertThat(res2.trustScore()).isEqualTo(900);
        assertThat(res2.recommendation()).isEqualTo("CHALLENGE_MFA");

        // 3 accounts: 1000 - 250 = 750 (MEDIUM, multiAccount = true)
        DeviceRiskEngine.DeviceRiskAssessment res3 = riskEngine.evaluate(req, false, false, 3);
        assertThat(res3.trustScore()).isEqualTo(750);
        assertThat(res3.multiAccountingRisk()).isTrue();

        // 4 accounts: 1000 - 500 = 500 (HIGH, multiAccount = true)
        DeviceRiskEngine.DeviceRiskAssessment res4 = riskEngine.evaluate(req, false, false, 4);
        assertThat(res4.trustScore()).isEqualTo(500);
        assertThat(res4.riskRating()).isEqualTo("HIGH");
        assertThat(res4.multiAccountingRisk()).isTrue();
    }

    @Test
    @DisplayName("Given compound high risk factors, When evaluated, Then score is clamped to 0 and rating is CRITICAL with BLOCK")
    void testEvaluate_CompoundMaxRisk() {
        DeviceTelemetryRequest badReq = new DeviceTelemetryRequest(
                "d-bad", "c-syndicate", "fp-bad", "br-bad", null, null, null, "Android", "Custom", "1", "RootedDevice", "800x600",
                true, true, true, true, // 300 + 300 + 350 + 350 = 1300
                "1.2.3.4", "RUS", "Moscow", "RU", 55.7, 37.6, "Hosting", "AS99",
                true, true, true, true, // 150 + 350 + 200 + 300 = 1000
                null, null, null, true
        );

        DeviceRiskEngine.DeviceRiskAssessment res = riskEngine.evaluate(badReq, true, true, 5); // + 400 + 250 + 500 = 1150
        assertThat(res.trustScore()).isEqualTo(0);
        assertThat(res.riskRating()).isEqualTo("CRITICAL");
        assertThat(res.recommendation()).isEqualTo("BLOCK");
        assertThat(res.tamperingDetected()).isTrue();
        assertThat(res.networkRiskDetected()).isTrue();
    }
}
