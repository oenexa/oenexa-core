package org.oenexa.admin.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.admin.controller.AdminLaunchController;
import org.oenexa.admin.service.LaunchRolloutService.*;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 6 LaunchRolloutService & AdminLaunchController BDD Test Suite")
class LaunchRolloutServiceTest {

    @Test
    @DisplayName("Given Private Beta stage, When user is allowlisted vs non-allowlisted, Then enforces invite/allowlist gate")
    void givenPrivateBeta_whenEvaluatingAccess_thenEnforcesAllowlist() {
        // Given
        LaunchRolloutService service = new LaunchRolloutService();
        AdminLaunchController controller = new AdminLaunchController(service);
        service.addPrivateBetaUser("user-alpha");

        // When
        var allowedResp = controller.checkBetaAccess(new BetaAccessCheckRequest("user-alpha", null));
        var deniedResp = controller.checkBetaAccess(new BetaAccessCheckRequest("user-unknown", "wrong"));

        // Then
        assertEquals(HttpStatus.OK, allowedResp.getStatusCode());
        assertTrue(((BetaAccessCheckResponse) allowedResp.getBody()).allowed());
        assertFalse(((BetaAccessCheckResponse) deniedResp.getBody()).allowed());
        assertEquals(1, controller.getStatus().getBody().privateBetaAllowlistCount());
        assertEquals("PRIVATE_BETA", service.getFeatureSummary().get("stage"));
    }

    @Test
    @DisplayName("Given un-audited platform, When promoting to GA, Then blocks with 409 Conflict until 3rd-party audit sign-off")
    void givenUnauditedPlatform_whenPromotingToGa_thenRequiresAuditSignOff() {
        // Given
        LaunchRolloutService service = new LaunchRolloutService();
        AdminLaunchController controller = new AdminLaunchController(service);

        // When: attempt GA promotion without audit sign-off
        var blocked = controller.updateStage(new UpdateLaunchStageRequest(LaunchStage.GENERAL_AVAILABILITY, 100, false));
        assertEquals(HttpStatus.CONFLICT, blocked.getStatusCode());

        // When: transition to PUBLIC_BETA with 100% rollout
        var publicBeta = controller.updateStage(new UpdateLaunchStageRequest(LaunchStage.PUBLIC_BETA, 100, false));
        assertEquals(HttpStatus.OK, publicBeta.getStatusCode());
        assertTrue(((BetaAccessCheckResponse) controller.checkBetaAccess(new BetaAccessCheckRequest("any-user", null)).getBody()).allowed());

        // When: transition to PUBLIC_BETA with 0% rollout
        controller.updateStage(new UpdateLaunchStageRequest(LaunchStage.PUBLIC_BETA, 0, false));
        assertFalse(((BetaAccessCheckResponse) controller.checkBetaAccess(new BetaAccessCheckRequest("waitlist-user", null)).getBody()).allowed());

        // When: promote to GA with 3rd-party audit sign-off
        var ga = controller.updateStage(new UpdateLaunchStageRequest(LaunchStage.GENERAL_AVAILABILITY, 100, true));
        assertEquals(HttpStatus.OK, ga.getStatusCode());
        assertTrue(((LaunchStatusDto) ga.getBody()).thirdPartyAuditSignedOff());
        assertTrue(((BetaAccessCheckResponse) controller.checkBetaAccess(new BetaAccessCheckRequest("public-user", null)).getBody()).allowed());
    }

    @Test
    @DisplayName("Given iOS and Android clients with varying semver versions, When checking compatibility, Then returns force-upgrade or update flags accurately")
    void givenMobileClients_whenCheckingCompatibility_thenEvaluatesSemverRules() {
        // Given
        LaunchRolloutService service = new LaunchRolloutService();
        AdminLaunchController controller = new AdminLaunchController(service);

        // When
        var oldIos = (MobileCompatibilityResponse) controller.checkMobileCompatibility(MobilePlatform.IOS, "0.9.5").getBody();
        var validAndroid = (MobileCompatibilityResponse) controller.checkMobileCompatibility(MobilePlatform.ANDROID, "1.1.0").getBody();
        var latestIos = (MobileCompatibilityResponse) controller.checkMobileCompatibility(MobilePlatform.IOS, "1.2.0").getBody();

        // Then
        assertFalse(oldIos.compatible());
        assertTrue(oldIos.forceUpgradeRequired());
        assertTrue(validAndroid.compatible());
        assertTrue(validAndroid.updateAvailable());
        assertTrue(latestIos.compatible());
        assertFalse(latestIos.updateAvailable());
    }

    @Test
    @DisplayName("Given invalid launch inputs, When controller endpoints invoked, Then returns 400 Bad Request")
    void givenInvalidInputs_whenCalled_thenReturnsBadRequest() {
        // Given
        LaunchRolloutService service = new LaunchRolloutService();
        AdminLaunchController controller = new AdminLaunchController(service);

        // When / Then
        assertEquals(HttpStatus.BAD_REQUEST, controller.updateStage(null).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.updateStage(new UpdateLaunchStageRequest(LaunchStage.PUBLIC_BETA, 150, null)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.checkBetaAccess(new BetaAccessCheckRequest("", null)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.checkMobileCompatibility(MobilePlatform.IOS, " ").getStatusCode());
        assertThrows(IllegalArgumentException.class, () -> service.addPrivateBetaUser(" "));
    }

    @Test
    @DisplayName("Given configured Private Beta invite code and short semver strings, When evaluated, Then authorizes valid invite and pads missing semver segments")
    void givenInviteCodeAndShortSemver_whenEvaluated_thenCoversInviteAndPaddingBranches() {
        // Given
        LaunchRolloutService service = new LaunchRolloutService();
        ReflectionTestUtils.setField(service, "privateBetaInviteCode", "OENEXA-BETA-2026");

        // When
        BetaAccessCheckResponse validInvite = service.evaluateBetaAccess(new BetaAccessCheckRequest("new-user", " OENEXA-BETA-2026 "));
        BetaAccessCheckResponse nullInvite = service.evaluateBetaAccess(new BetaAccessCheckRequest("new-user", null));
        BetaAccessCheckResponse wrongInvite = service.evaluateBetaAccess(new BetaAccessCheckRequest("new-user", "WRONG"));

        // Then
        assertTrue(validInvite.allowed());
        assertFalse(nullInvite.allowed());
        assertFalse(wrongInvite.allowed());
        assertEquals(0, LaunchRolloutService.compareSemver("1.2", "1.2.0"));
        assertEquals(0, LaunchRolloutService.compareSemver("1.2.0", "1.2"));
    }
}
