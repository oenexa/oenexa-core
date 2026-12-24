package org.oenexa.admin.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Phase 6 Launch, Beta Rollout & Mobile Client Compatibility Service.
 * Manages Private Beta -> Public Beta -> General Availability transitions,
 * deterministic user cohort gating, and iOS/Android semver compatibility checks.
 */
@Service
public class LaunchRolloutService {

    public enum LaunchStage {
        PRIVATE_BETA, PUBLIC_BETA, GENERAL_AVAILABILITY
    }

    public enum MobilePlatform {
        IOS, ANDROID
    }

    public record LaunchStatusDto(
            LaunchStage stage,
            int publicBetaRolloutPercent,
            int privateBetaAllowlistCount,
            String iosMinVersion,
            String iosLatestVersion,
            String androidMinVersion,
            String androidLatestVersion,
            boolean thirdPartyAuditSignedOff,
            Instant updatedAt
    ) {}

    public record UpdateLaunchStageRequest(
            LaunchStage stage,
            Integer publicBetaRolloutPercent,
            Boolean thirdPartyAuditSignedOff
    ) {}

    public record BetaAccessCheckRequest(
            String userId,
            String inviteCode
    ) {}

    public record BetaAccessCheckResponse(
            boolean allowed,
            LaunchStage stage,
            String reason
    ) {}

    public record MobileCompatibilityResponse(
            MobilePlatform platform,
            String clientVersion,
            String minSupportedVersion,
            String latestVersion,
            boolean compatible,
            boolean forceUpgradeRequired,
            boolean updateAvailable
    ) {}

    private final AtomicReference<LaunchStage> currentStage;
    private volatile int publicBetaRolloutPercent;
    private volatile boolean thirdPartyAuditSignedOff;
    private volatile Instant updatedAt = Instant.now();

    private final Set<String> privateBetaAllowlist = ConcurrentHashMap.newKeySet();
    private final AdminImmutableAuditEmitter auditEmitter = new AdminImmutableAuditEmitter();

    @Value("${oenexa.launch.private-beta-invite-code:}")
    private String privateBetaInviteCode = "";

    @Value("${oenexa.mobile.ios.min-version:1.0.0}")
    private String iosMinVersion = "1.0.0";

    @Value("${oenexa.mobile.ios.latest-version:1.2.0}")
    private String iosLatestVersion = "1.2.0";

    @Value("${oenexa.mobile.android.min-version:1.0.0}")
    private String androidMinVersion = "1.0.0";

    @Value("${oenexa.mobile.android.latest-version:1.2.0}")
    private String androidLatestVersion = "1.2.0";

    public LaunchRolloutService() {
        this(LaunchStage.PRIVATE_BETA, 25, false);
    }

    public LaunchRolloutService(LaunchStage initialStage, int publicBetaRolloutPercent, boolean thirdPartyAuditSignedOff) {
        this.currentStage = new AtomicReference<>(initialStage);
        this.publicBetaRolloutPercent = publicBetaRolloutPercent;
        this.thirdPartyAuditSignedOff = thirdPartyAuditSignedOff;
    }

    public LaunchStatusDto getStatus() {
        return new LaunchStatusDto(
                currentStage.get(),
                publicBetaRolloutPercent,
                privateBetaAllowlist.size(),
                iosMinVersion,
                iosLatestVersion,
                androidMinVersion,
                androidLatestVersion,
                thirdPartyAuditSignedOff,
                updatedAt
        );
    }

    public LaunchStatusDto updateStage(UpdateLaunchStageRequest request) {
        if (request == null || request.stage() == null) {
            throw new IllegalArgumentException("Launch stage is required");
        }
        if (request.thirdPartyAuditSignedOff() != null) {
            this.thirdPartyAuditSignedOff = request.thirdPartyAuditSignedOff();
        }
        if (request.stage() == LaunchStage.GENERAL_AVAILABILITY && !this.thirdPartyAuditSignedOff) {
            throw new IllegalStateException("Cannot promote to GENERAL_AVAILABILITY before 3rd-party security audit sign-off");
        }
        if (request.publicBetaRolloutPercent() != null) {
            int pct = request.publicBetaRolloutPercent();
            if (pct < 0 || pct > 100) {
                throw new IllegalArgumentException("publicBetaRolloutPercent must be between 0 and 100");
            }
            this.publicBetaRolloutPercent = pct;
        }
        this.currentStage.set(request.stage());
        this.updatedAt = Instant.now();
        auditEmitter.emit("ADMIN_SYSTEM", "LAUNCH_STAGE_UPDATED", request.stage().name());
        return getStatus();
    }

    public void addPrivateBetaUser(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must not be blank");
        }
        privateBetaAllowlist.add(userId.trim());
        auditEmitter.emit("ADMIN_SYSTEM", "PRIVATE_BETA_USER_ADDED", userId.trim());
    }

    public BetaAccessCheckResponse evaluateBetaAccess(BetaAccessCheckRequest request) {
        if (request == null || request.userId() == null || request.userId().isBlank()) {
            throw new IllegalArgumentException("userId is required");
        }
        String uid = request.userId().trim();
        LaunchStage stage = currentStage.get();

        if (stage == LaunchStage.GENERAL_AVAILABILITY) {
            return new BetaAccessCheckResponse(true, stage, "OPEN_GA");
        }
        if (stage == LaunchStage.PRIVATE_BETA) {
            boolean allowlisted = privateBetaAllowlist.contains(uid);
            boolean inviteValid = !privateBetaInviteCode.isBlank()
                    && request.inviteCode() != null
                    && privateBetaInviteCode.equals(request.inviteCode().trim());
            if (allowlisted || inviteValid) {
                return new BetaAccessCheckResponse(true, stage, "PRIVATE_BETA_AUTHORIZED");
            }
            return new BetaAccessCheckResponse(false, stage, "PRIVATE_BETA_INVITE_REQUIRED");
        }

        // PUBLIC_BETA: deterministic hash bucket against configured rollout percentage
        int bucket = Math.floorMod(uid.hashCode(), 100);
        boolean admitted = privateBetaAllowlist.contains(uid) || bucket < publicBetaRolloutPercent;
        return new BetaAccessCheckResponse(
                admitted,
                stage,
                admitted ? "PUBLIC_BETA_ADMITTED" : "PUBLIC_BETA_WAITLIST"
        );
    }

    public MobileCompatibilityResponse checkMobileCompatibility(MobilePlatform platform, String clientVersion) {
        if (platform == null || clientVersion == null || clientVersion.isBlank()) {
            throw new IllegalArgumentException("platform and clientVersion are required");
        }
        String minVer = platform == MobilePlatform.IOS ? iosMinVersion : androidMinVersion;
        String latestVer = platform == MobilePlatform.IOS ? iosLatestVersion : androidLatestVersion;

        int cmpMin = compareSemver(clientVersion.trim(), minVer);
        int cmpLatest = compareSemver(clientVersion.trim(), latestVer);
        boolean compatible = cmpMin >= 0;
        return new MobileCompatibilityResponse(
                platform,
                clientVersion.trim(),
                minVer,
                latestVer,
                compatible,
                !compatible,
                cmpLatest < 0
        );
    }

    public Map<String, Object> getFeatureSummary() {
        return Map.of(
                "stage", currentStage.get().name(),
                "auditSignedOff", thirdPartyAuditSignedOff,
                "iosMinVersion", iosMinVersion,
                "androidMinVersion", androidMinVersion
        );
    }

    static int compareSemver(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? Integer.parseInt(pa[i]) : 0;
            int vb = i < pb.length ? Integer.parseInt(pb[i]) : 0;
            if (va != vb) {
                return Integer.compare(va, vb);
            }
        }
        return 0;
    }
}
