package org.oenexa.kyc.service;

import org.oenexa.kyc.dto.request.*;
import org.oenexa.kyc.dto.response.*;
import org.oenexa.kyc.entity.DocumentType;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.UUID;

public interface KycService {
    // Existing endpoints (backward compatibility)
    KycProfileDto getKycStatus(UUID userId);
    KycProfileDto submitKyc(UUID userId, SubmitKycRequest request);
    DocumentDto uploadDocument(UUID userId, DocumentType documentType, MultipartFile file);
    KycProfileDto adminReview(UUID userId, AdminReviewRequest request);

    // Enterprise endpoints
    EnterpriseKycProfileDto startKyc(UUID userId, KycStartRequest request);
    EnterpriseKycProfileDto submitEnterpriseKyc(UUID userId, KycSubmitDtoRequest request);
    EnterpriseKycProfileDto approveKyc(UUID userId, KycApprovalRequest request);
    EnterpriseKycProfileDto rejectKyc(UUID userId, KycRejectionRequest request);
    EnterpriseKycProfileDto reviewKyc(UUID userId, KycReviewDtoRequest request);
    EnterpriseKycProfileDto getEnterpriseKycStatus(UUID userId);
    ExplainableDecisionDto evaluateCustomerKyc(
            UUID userId,
            String countryCode,
            String productType,
            String channel,
            boolean isTorOrVpn,
            BigDecimal ownershipPercentage
    );

    // Real-World Scenario Tier Verification Endpoints
    RealKycOverviewDto getRealKycOverview(UUID userId);
    RealKycOverviewDto submitTier1(UUID userId, RealTier1SubmissionRequest request);
    RealKycOverviewDto submitTier2(UUID userId, RealTier2SubmissionRequest request);
    RealKycOverviewDto submitTier3(UUID userId, RealTier3SubmissionRequest request);
}
