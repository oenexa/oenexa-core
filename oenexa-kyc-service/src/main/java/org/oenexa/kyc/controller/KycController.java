package org.oenexa.kyc.controller;

import org.oenexa.common.constant.KycLevel;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.kyc.dto.request.*;
import org.oenexa.kyc.dto.response.*;
import org.oenexa.kyc.entity.DocumentType;
import org.oenexa.kyc.entity.DueDiligenceType;
import org.oenexa.kyc.entity.KycTier;
import org.oenexa.kyc.service.KycService;
import org.oenexa.security.common.util.SecurityUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/kyc")
public class KycController {

    private final KycService kycService;

    public KycController(KycService kycService) {
        this.kycService = kycService;
    }

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<KycProfileDto>> getKycStatus() {
        UUID userId = SecurityUtils.getCurrentUserId();
        KycProfileDto profile = kycService.getKycStatus(userId);
        return ResponseEntity.ok(ApiResponse.success("KYC profile status retrieved", profile));
    }

    @GetMapping("/enterprise/status")
    public ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> getEnterpriseKycStatus(
            @RequestParam(value = "userId", required = false) UUID targetUserId
    ) {
        UUID userId = resolveAuthorizedUserId(targetUserId);
        EnterpriseKycProfileDto profile = kycService.getEnterpriseKycStatus(userId);
        return ResponseEntity.ok(ApiResponse.success("Enterprise KYC profile status retrieved", profile));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Real-World Scenario Tier Verification Endpoints
    // ─────────────────────────────────────────────────────────────────────────

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<RealKycOverviewDto>> getRealKycOverview(
            @RequestParam(value = "userId", required = false) UUID targetUserId
    ) {
        UUID userId = resolveAuthorizedUserId(targetUserId);
        RealKycOverviewDto overview = kycService.getRealKycOverview(userId);
        return ResponseEntity.ok(ApiResponse.success("Real scenario KYC overview retrieved", overview));
    }

    @PostMapping("/verify/tier1")
    public ResponseEntity<ApiResponse<RealKycOverviewDto>> submitTier1(
            @RequestParam(value = "userId", required = false) UUID targetUserId,
            @Validated @RequestBody RealTier1SubmissionRequest request
    ) {
        UUID userId = resolveAuthorizedUserId(targetUserId);
        RealKycOverviewDto overview = kycService.submitTier1(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Tier 1 Basic Identity verification completed", overview));
    }

    @PostMapping("/verify/tier2")
    public ResponseEntity<ApiResponse<RealKycOverviewDto>> submitTier2(
            @RequestParam(value = "userId", required = false) UUID targetUserId,
            @Validated @RequestBody RealTier2SubmissionRequest request
    ) {
        UUID userId = resolveAuthorizedUserId(targetUserId);
        RealKycOverviewDto overview = kycService.submitTier2(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Tier 2 Government ID and Biometric verification evaluated", overview));
    }

    @PostMapping("/verify/tier3")
    public ResponseEntity<ApiResponse<RealKycOverviewDto>> submitTier3(
            @RequestParam(value = "userId", required = false) UUID targetUserId,
            @Validated @RequestBody RealTier3SubmissionRequest request
    ) {
        UUID userId = resolveAuthorizedUserId(targetUserId);
        RealKycOverviewDto overview = kycService.submitTier3(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Tier 3 Proof of Address verification completed", overview));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Standard Enterprise Endpoints
    // ─────────────────────────────────────────────────────────────────────────

    @PostMapping
    public ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> initializeKyc(
            @RequestBody(required = false) KycStartRequest request
    ) {
        UUID userId = SecurityUtils.getCurrentUserId();
        KycStartRequest startRequest = request != null ? request : new KycStartRequest(
                KycLevel.LEVEL_1, KycTier.TIER_0_UNVERIFIED, DueDiligenceType.CDD
        );
        EnterpriseKycProfileDto profile = kycService.startKyc(userId, startRequest);
        return ResponseEntity.ok(ApiResponse.success("KYC profile initialized successfully", profile));
    }

    @PostMapping("/start")
    public ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> startKyc(
            @Validated @RequestBody KycStartRequest request
    ) {
        UUID userId = SecurityUtils.getCurrentUserId();
        EnterpriseKycProfileDto profile = kycService.startKyc(userId, request);
        return ResponseEntity.ok(ApiResponse.success("KYC onboarding workflow started", profile));
    }

    @PostMapping("/submit")
    public ResponseEntity<ApiResponse<KycProfileDto>> submitKyc(@Validated @RequestBody SubmitKycRequest request) {
        UUID userId = SecurityUtils.getCurrentUserId();
        KycProfileDto profile = kycService.submitKyc(userId, request);
        return ResponseEntity.ok(ApiResponse.success("KYC submission accepted for review", profile));
    }

    @PostMapping("/submit-enterprise")
    public ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> submitEnterpriseKyc(
            @Validated @RequestBody KycSubmitDtoRequest request
    ) {
        UUID userId = SecurityUtils.getCurrentUserId();
        EnterpriseKycProfileDto profile = kycService.submitEnterpriseKyc(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Enterprise KYC submission evaluated", profile));
    }

    @PostMapping("/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> approveKyc(
            @RequestParam(value = "userId", required = false) UUID targetUserId,
            @Validated @RequestBody KycApprovalRequest request
    ) {
        UUID userId = targetUserId != null ? targetUserId : SecurityUtils.getCurrentUserId();
        EnterpriseKycProfileDto profile = kycService.approveKyc(userId, request);
        return ResponseEntity.ok(ApiResponse.success("KYC compliance profile approved", profile));
    }

    @PostMapping("/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> rejectKyc(
            @RequestParam(value = "userId", required = false) UUID targetUserId,
            @Validated @RequestBody KycRejectionRequest request
    ) {
        UUID userId = targetUserId != null ? targetUserId : SecurityUtils.getCurrentUserId();
        EnterpriseKycProfileDto profile = kycService.rejectKyc(userId, request);
        return ResponseEntity.ok(ApiResponse.success("KYC compliance profile rejected", profile));
    }

    @PostMapping("/review")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> reviewKyc(
            @RequestParam(value = "userId", required = false) UUID targetUserId,
            @Validated @RequestBody KycReviewDtoRequest request
    ) {
        UUID userId = targetUserId != null ? targetUserId : SecurityUtils.getCurrentUserId();
        EnterpriseKycProfileDto profile = kycService.reviewKyc(userId, request);
        return ResponseEntity.ok(ApiResponse.success("KYC review status updated", profile));
    }

    @PostMapping(value = "/documents", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<DocumentDto>> uploadDocument(
            @RequestParam("documentType") DocumentType documentType,
            @RequestParam("file") MultipartFile file
    ) {
        UUID userId = SecurityUtils.getCurrentUserId();
        DocumentDto document = kycService.uploadDocument(userId, documentType, file);
        return ResponseEntity.ok(ApiResponse.success("KYC document uploaded successfully", document));
    }

    @PostMapping("/admin/review/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<KycProfileDto>> adminReview(
            @PathVariable UUID userId,
            @Validated @RequestBody AdminReviewRequest request
    ) {
        KycProfileDto profile = kycService.adminReview(userId, request);
        return ResponseEntity.ok(ApiResponse.success("KYC admin review updated successfully", profile));
    }

    @GetMapping("/tiers")
    public ResponseEntity<ApiResponse<List<KycTierInfoDto>>> getTiers() {
        List<KycTierInfoDto> tiers = Arrays.stream(KycTier.values())
                .map(tier -> new KycTierInfoDto(
                        tier,
                        tier.name(),
                        tier.getDailyLimit(),
                        tier.getMonthlyLimit(),
                        tier.getDescription()
                ))
                .collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success("KYC compliance tiers retrieved", tiers));
    }

    private UUID resolveAuthorizedUserId(UUID targetUserId) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        if (targetUserId == null || targetUserId.equals(currentUserId)) {
            return currentUserId;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        if (!isAdmin) {
            throw new AccessDeniedException("Only admins can access another user's KYC profile");
        }
        return targetUserId;
    }
}
