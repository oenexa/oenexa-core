package org.oenexa.kyc.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.kyc.config.TestKafkaConfig;
import org.oenexa.kyc.dto.request.AdminReviewRequest;
import org.oenexa.kyc.dto.response.KycProfileDto;
import org.oenexa.kyc.entity.DocumentEntity;
import org.oenexa.kyc.entity.DocumentType;
import org.oenexa.kyc.entity.KycProfileEntity;
import org.oenexa.kyc.entity.KycStatus;
import org.oenexa.kyc.entity.KycTier;
import org.oenexa.kyc.repository.DocumentRepository;
import org.oenexa.kyc.repository.KycProfileRepository;
import org.oenexa.kyc.service.impl.InternalKycProviderServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@DisplayName("InternalKycProviderServiceImpl Integration Test Suite")
class InternalKycProviderServiceImplTest {

    @Autowired
    private InternalKycProviderServiceImpl providerService;

    @Autowired
    private KycProfileRepository kycProfileRepository;

    @Autowired
    private DocumentRepository documentRepository;

    @BeforeEach
    void setUp() {
        documentRepository.deleteAll();
        kycProfileRepository.deleteAll();
    }

    @Test
    @DisplayName("Given admin review with VERIFIED, Then status is set to VERIFIED and tier upgraded to TIER_1_BASIC")
    void testProcessAdminReview_Verified() {
        UUID userId = UUID.randomUUID();
        KycProfileEntity profile = new KycProfileEntity();
        profile.setUserId(userId);
        profile.setStatus(KycStatus.PENDING);
        profile.setCurrentTier(KycTier.TIER_0_UNVERIFIED);
        KycProfileEntity saved = kycProfileRepository.save(profile);

        DocumentEntity doc = new DocumentEntity();
        doc.setKycProfileId(saved.getId());
        doc.setDocumentType(DocumentType.PASSPORT);
        doc.setDocumentUrl("https://storage.oenexa.com/kyc/test.jpg");
        documentRepository.save(doc);

        AdminReviewRequest req = new AdminReviewRequest(KycStatus.VERIFIED, null);
        KycProfileDto result = providerService.processAdminReview(userId, req);

        assertThat(result.status()).isEqualTo(KycStatus.VERIFIED);
        assertThat(result.currentTier()).isEqualTo(KycTier.TIER_1_BASIC);
        assertThat(result.rejectionReason()).isNull();
    }

    @Test
    @DisplayName("Given admin review with REJECTED, Then status is REJECTED, tier is TIER_0_UNVERIFIED, and rejection reason is saved")
    void testProcessAdminReview_Rejected() {
        UUID userId = UUID.randomUUID();
        KycProfileEntity profile = new KycProfileEntity();
        profile.setUserId(userId);
        profile.setStatus(KycStatus.IN_REVIEW);
        profile.setCurrentTier(KycTier.TIER_1_BASIC);
        kycProfileRepository.save(profile);

        AdminReviewRequest req = new AdminReviewRequest(KycStatus.REJECTED, "Invalid documents provided");
        KycProfileDto result = providerService.processAdminReview(userId, req);

        assertThat(result.status()).isEqualTo(KycStatus.REJECTED);
        assertThat(result.currentTier()).isEqualTo(KycTier.TIER_0_UNVERIFIED);
        assertThat(result.rejectionReason()).isEqualTo("Invalid documents provided");
    }

    @Test
    @DisplayName("Given admin review with IN_REVIEW (other), Then status is IN_REVIEW and rejection reason is cleared")
    void testProcessAdminReview_OtherStatus() {
        UUID userId = UUID.randomUUID();
        KycProfileEntity profile = new KycProfileEntity();
        profile.setUserId(userId);
        profile.setStatus(KycStatus.PENDING);
        profile.setCurrentTier(null); // test null currentTier branch
        profile.setRejectionReason("Previous reason");
        kycProfileRepository.save(profile);

        AdminReviewRequest req = new AdminReviewRequest(KycStatus.IN_REVIEW, null);
        KycProfileDto result = providerService.processAdminReview(userId, req);

        assertThat(result.status()).isEqualTo(KycStatus.IN_REVIEW);
        assertThat(result.currentTier()).isEqualTo(KycTier.TIER_0_UNVERIFIED);
        assertThat(result.rejectionReason()).isNull();
    }

    @Test
    @DisplayName("Given non-existent user, When processAdminReview is called, Then throw ResourceNotFoundException")
    void testProcessAdminReview_NotFound() {
        UUID userId = UUID.randomUUID();
        AdminReviewRequest req = new AdminReviewRequest(KycStatus.VERIFIED, null);
        assertThatThrownBy(() -> providerService.processAdminReview(userId, req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("KYC profile not found");
    }
}
