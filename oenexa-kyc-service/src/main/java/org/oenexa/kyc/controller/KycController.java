package org.oenexa.kyc.controller;

import org.oenexa.common.dto.ApiResponse;
import org.oenexa.kyc.dto.request.AdminReviewRequest;
import org.oenexa.kyc.dto.request.SubmitKycRequest;
import org.oenexa.kyc.dto.response.DocumentDto;
import org.oenexa.kyc.dto.response.KycProfileDto;
import org.oenexa.kyc.dto.response.KycTierInfoDto;
import org.oenexa.kyc.entity.DocumentType;
import org.oenexa.kyc.entity.KycTier;
import org.oenexa.kyc.service.KycService;
import org.oenexa.security.common.util.SecurityUtils;
import org.springframework.http.ResponseEntity;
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

    @PostMapping("/submit")
    public ResponseEntity<ApiResponse<KycProfileDto>> submitKyc(@Validated @RequestBody SubmitKycRequest request) {
        UUID userId = SecurityUtils.getCurrentUserId();
        KycProfileDto profile = kycService.submitKyc(userId, request);
        return ResponseEntity.ok(ApiResponse.success("KYC submission accepted for review", profile));
    }

    @PostMapping(value = "/documents", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<DocumentDto>> uploadDocument(
            @RequestParam("documentType") DocumentType documentType,
            @RequestParam("file") MultipartFile file) {
        UUID userId = SecurityUtils.getCurrentUserId();
        DocumentDto document = kycService.uploadDocument(userId, documentType, file);
        return ResponseEntity.ok(ApiResponse.success("KYC document uploaded successfully", document));
    }

    @PostMapping("/admin/review/{userId}")
    public ResponseEntity<ApiResponse<KycProfileDto>> adminReview(
            @PathVariable UUID userId,
            @Validated @RequestBody AdminReviewRequest request) {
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
}
