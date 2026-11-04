package org.oenexa.kyc.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.KycLevel;
import org.oenexa.common.constant.SourceOfFundsType;
import org.oenexa.common.constant.SourceOfWealthType;
import org.oenexa.kyc.config.TestKafkaConfig;
import org.oenexa.kyc.dto.request.*;
import org.oenexa.kyc.dto.response.DocumentDto;
import org.oenexa.kyc.dto.response.EnterpriseKycProfileDto;
import org.oenexa.kyc.dto.response.ExplainableDecisionDto;
import org.oenexa.kyc.dto.response.KycProfileDto;
import org.oenexa.kyc.entity.*;
import org.oenexa.kyc.repository.*;
import org.oenexa.kyc.service.impl.KycServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@DisplayName("KycServiceImpl Test Suite - Zero Mockito")
public class KycServiceImplTest {

    @Autowired
    private KycServiceImpl kycService;

    @Autowired
    private KycProfileRepository kycProfileRepository;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private SourceOfFundsRepository fundsRepository;

    @Autowired
    private SourceOfWealthRepository wealthRepository;

    @Autowired
    private PepScreeningRepository pepRepository;

    @Autowired
    private SanctionsScreeningRepository sanctionsRepository;

    @Autowired
    private KycRiskAssessmentRepository riskAssessmentRepository;

    @Autowired
    private KycTrustAssessmentRepository trustAssessmentRepository;

    @Autowired
    private KycDecisionRepository decisionRepository;

    @BeforeEach
    @AfterEach
    void cleanUp() {
        documentRepository.deleteAll();
        fundsRepository.deleteAll();
        wealthRepository.deleteAll();
        pepRepository.deleteAll();
        sanctionsRepository.deleteAll();
        riskAssessmentRepository.deleteAll();
        trustAssessmentRepository.deleteAll();
        decisionRepository.deleteAll();
        kycProfileRepository.deleteAll();
    }

    @Test
    @DisplayName("Given new user ID, When getKycStatus is requested, Then a pending KYC profile is created and returned")
    void testGetKycStatus_WhenNewProfile_ShouldCreateAndReturnPending() {
        UUID userId = UUID.randomUUID();
        KycProfileDto profile = kycService.getKycStatus(userId);

        assertThat(profile).isNotNull();
        assertThat(profile.userId()).isEqualTo(userId);
        assertThat(profile.status()).isEqualTo(KycStatus.PENDING);
        assertThat(profile.documents()).isEmpty();
    }

    @Test
    @DisplayName("Given existing user with uploaded documents, When getKycStatus is requested, Then profile with attached documents is returned")
    void testGetKycStatus_WhenExistingProfile_ShouldReturnExistingWithDocs() {
        UUID userId = UUID.randomUUID();
        kycService.getKycStatus(userId);
        MockMultipartFile file = new MockMultipartFile("file", "passport.jpg", "image/jpeg", "dummy content".getBytes());
        kycService.uploadDocument(userId, DocumentType.PASSPORT, file);

        KycProfileDto profile = kycService.getKycStatus(userId);

        assertThat(profile).isNotNull();
        assertThat(profile.userId()).isEqualTo(userId);
        assertThat(profile.documents()).hasSize(1);
        assertThat(profile.documents().get(0).documentType()).isEqualTo(DocumentType.PASSPORT);
    }

    @Test
    @DisplayName("Given existing profile, When submitKyc is called with all fields and minimal fields, Then profile transitions to IN_REVIEW")
    void testSubmitKyc() {
        UUID userId = UUID.randomUUID();
        kycService.getKycStatus(userId);

        // 1. All fields present
        SubmitKycRequest request = new SubmitKycRequest(
                "Info", "123 Wall St", "New York", "NY", "10005", "US", "USA", "ID-12345", "TAX-999",
                SourceOfFundsType.EMPLOYMENT, new BigDecimal("100000.00"), "Corp", "Engineer",
                SourceOfWealthType.SAVINGS_HISTORY, new BigDecimal("250000.00"), "Savings", "Notes"
        );
        KycProfileDto updated = kycService.submitKyc(userId, request);
        assertThat(updated.status()).isEqualTo(KycStatus.IN_REVIEW);

        // 2. Minimal fields (null address, sof, sow)
        SubmitKycRequest minimalReq = new SubmitKycRequest("Minimal notes only");
        KycProfileDto updated2 = kycService.submitKyc(userId, minimalReq);
        assertThat(updated2.status()).isEqualTo(KycStatus.IN_REVIEW);

        UUID nonExistent = UUID.randomUUID();
        assertThatThrownBy(() -> kycService.submitKyc(nonExistent, request))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("KYC profile not found");
    }

    @Test
    @DisplayName("Given admin review request, When adminReview is invoked, Then delegate to provider")
    void testAdminReview() {
        UUID userId = UUID.randomUUID();
        kycService.getKycStatus(userId);

        AdminReviewRequest req = new AdminReviewRequest(KycStatus.VERIFIED, null);
        KycProfileDto reviewed = kycService.adminReview(userId, req);

        assertThat(reviewed.status()).isEqualTo(KycStatus.VERIFIED);
    }

    @Test
    @DisplayName("Given startKyc request with levels and tiers, When startKyc is executed, Then initialize and return enterprise DTO")
    void testStartKyc() {
        UUID userId = UUID.randomUUID();

        // 1. With all fields
        KycStartRequest req1 = new KycStartRequest(
                KycLevel.LEVEL_3, KycTier.TIER_3_ENHANCED, DueDiligenceType.EDD
        );
        EnterpriseKycProfileDto dto1 = kycService.startKyc(userId, req1);
        assertThat(dto1.kycLevel()).isEqualTo(KycLevel.LEVEL_3);
        assertThat(dto1.currentTier()).isEqualTo(KycTier.TIER_3_ENHANCED);
        assertThat(dto1.dueDiligenceType()).isEqualTo(DueDiligenceType.EDD);

        // 2. With partial fields
        KycStartRequest req2 = new KycStartRequest(KycLevel.LEVEL_1, null, null);
        EnterpriseKycProfileDto dto2 = kycService.startKyc(userId, req2);
        assertThat(dto2.kycLevel()).isEqualTo(KycLevel.LEVEL_1);
    }

    @Test
    @DisplayName("Given submitEnterpriseKyc with clean data and docs, When auto-approve conditions met, Then verify status")
    void testSubmitEnterpriseKyc_AutoApprove() {
        UUID userId = UUID.randomUUID();
        kycService.getKycStatus(userId);

        // Upload doc so documentsVerified = true
        MockMultipartFile file = new MockMultipartFile("file", "passport.jpg", "image/jpeg", "content".getBytes());
        kycService.uploadDocument(userId, DocumentType.PASSPORT, file);

        KycSubmitDtoRequest request = new KycSubmitDtoRequest(
                "456 Market St", "San Francisco", "CA", "94105", "US", "USA", "ALICE-SMITH", "TAX-ALICE",
                SourceOfFundsType.EMPLOYMENT, new BigDecimal("150000.00"), "TechCorp", "VP",
                SourceOfWealthType.SAVINGS_HISTORY, new BigDecimal("500000.00"), "Stock grants", "None"
        );

        EnterpriseKycProfileDto result = kycService.submitEnterpriseKyc(userId, request);

        assertThat(result.status()).isEqualTo(KycStatus.VERIFIED);
        assertThat(result.approvedBy()).isEqualTo("AUTO_COMPLIANCE_ENGINE");
        assertThat(result.nextReKycDate()).isNotNull();
        assertThat(result.sourceOfFunds()).isNotEmpty();
        assertThat(result.sourceOfWealth()).isNotEmpty();
    }

    @Test
    @DisplayName("Given submitEnterpriseKyc with sanctioned entity name, When evaluated, Then status is AUTO_REJECT")
    void testSubmitEnterpriseKyc_AutoReject() {
        UUID userId = UUID.randomUUID();
        kycService.getKycStatus(userId);

        KycSubmitDtoRequest request = new KycSubmitDtoRequest(
                "Kremlin", "Moscow", "Moscow", "101000", "RU", "RUS", "VLADIMIR PUTIN", "TAX-RU",
                null, null, null, null, null, null, null, null
        );

        EnterpriseKycProfileDto result = kycService.submitEnterpriseKyc(userId, request);

        assertThat(result.status()).isEqualTo(KycStatus.REJECTED);
        assertThat(result.currentTier()).isEqualTo(KycTier.TIER_0_UNVERIFIED);
        assertThat(result.rejectionReason()).isEqualTo("SANCTIONS_REGULATORY_PROHIBITION");
    }

    @Test
    @DisplayName("Given submitEnterpriseKyc with PEP name, When evaluated, Then status is MANUAL_REVIEW (IN_REVIEW)")
    void testSubmitEnterpriseKyc_ManualReview() {
        UUID userId = UUID.randomUUID();
        kycService.getKycStatus(userId);

        KycSubmitDtoRequest request = new KycSubmitDtoRequest(
                "Elysee", "Paris", "IDF", "75008", "FR", "FRA", "EMMANUEL MACRON", "TAX-FR",
                null, null, null, null, null, null, null, null
        );

        EnterpriseKycProfileDto result = kycService.submitEnterpriseKyc(userId, request);

        assertThat(result.status()).isEqualTo(KycStatus.IN_REVIEW);
        assertThat(result.reviewRequired()).isTrue();
    }

    @Test
    @DisplayName("Given approveKyc request, When compliance officer approves, Then profile is approved and re-KYC scheduled")
    void testApproveKyc() {
        UUID userId = UUID.randomUUID();
        kycService.getKycStatus(userId);

        // With explicit tier and level
        KycApprovalRequest req1 = new KycApprovalRequest("ADMIN-01", "Compliance cleared", KycTier.TIER_3_ENHANCED, KycLevel.LEVEL_3);
        EnterpriseKycProfileDto approved1 = kycService.approveKyc(userId, req1);
        assertThat(approved1.status()).isEqualTo(KycStatus.VERIFIED);
        assertThat(approved1.approvedBy()).isEqualTo("ADMIN-01");
        assertThat(approved1.currentTier()).isEqualTo(KycTier.TIER_3_ENHANCED);
        assertThat(approved1.kycLevel()).isEqualTo(KycLevel.LEVEL_3);

        // Without explicit tier and level (defaults)
        KycApprovalRequest req2 = new KycApprovalRequest("ADMIN-02", "Default tier", null, null);
        EnterpriseKycProfileDto approved2 = kycService.approveKyc(userId, req2);
        assertThat(approved2.approvedBy()).isEqualTo("ADMIN-02");

        UUID nonExistent = UUID.randomUUID();
        assertThatThrownBy(() -> kycService.approveKyc(nonExistent, req1))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("KYC profile not found");
    }

    @Test
    @DisplayName("Given rejectKyc request, When compliance officer rejects, Then profile transitions to REJECTED")
    void testRejectKyc() {
        UUID userId = UUID.randomUUID();
        kycService.getKycStatus(userId);

        KycRejectionRequest req = new KycRejectionRequest("ADMIN-01", "Fraudulent passport", "FORGERY_DETECTED");
        EnterpriseKycProfileDto rejected = kycService.rejectKyc(userId, req);

        assertThat(rejected.status()).isEqualTo(KycStatus.REJECTED);
        assertThat(rejected.rejectionReason()).isEqualTo("Fraudulent passport");
        assertThat(rejected.currentTier()).isEqualTo(KycTier.TIER_0_UNVERIFIED);

        UUID nonExistent = UUID.randomUUID();
        assertThatThrownBy(() -> kycService.rejectKyc(nonExistent, req))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("KYC profile not found");
    }

    @Test
    @DisplayName("Given reviewKyc request, When compliance review or re-KYC is triggered, Then status is updated")
    void testReviewKyc() {
        UUID userId = UUID.randomUUID();
        kycService.getKycStatus(userId);

        // Trigger Re-KYC
        KycReviewDtoRequest req1 = new KycReviewDtoRequest("ADMIN-01", "Periodic re-KYC required", DueDiligenceType.ODD, true);
        EnterpriseKycProfileDto reviewed1 = kycService.reviewKyc(userId, req1);
        assertThat(reviewed1.status()).isEqualTo(KycStatus.RE_KYC_REQUIRED);
        assertThat(reviewed1.dueDiligenceType()).isEqualTo(DueDiligenceType.ODD);

        // Normal review without re-KYC trigger
        KycReviewDtoRequest req2 = new KycReviewDtoRequest("ADMIN-02", "Requesting additional SOF", null, false);
        EnterpriseKycProfileDto reviewed2 = kycService.reviewKyc(userId, req2);
        assertThat(reviewed2.status()).isEqualTo(KycStatus.IN_REVIEW);

        UUID nonExistent = UUID.randomUUID();
        assertThatThrownBy(() -> kycService.reviewKyc(nonExistent, req1))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("KYC profile not found");
    }

    @Test
    @DisplayName("Given customer, When evaluateCustomerKyc is invoked, Then explainable decision is produced")
    void testEvaluateCustomerKyc() {
        UUID userId = UUID.randomUUID();

        // 1. With idNumber set
        KycProfileEntity profile = kycProfileRepository.findByUserId(userId).orElseGet(() -> {
            KycProfileEntity p = new KycProfileEntity();
            p.setUserId(userId);
            p.setIdNumber("DOC-ID-999");
            return kycProfileRepository.save(p);
        });
        profile.setIdNumber("DOC-ID-999");
        kycProfileRepository.save(profile);

        ExplainableDecisionDto decision1 = kycService.evaluateCustomerKyc(
                userId, "US", "SPOT", "WEB", false, 0.0
        );
        assertThat(decision1).isNotNull();
        assertThat(decision1.decisionTimestamp()).isNotNull();

        // 2. With idNumber null
        UUID userWithoutId = UUID.randomUUID();
        ExplainableDecisionDto decision2 = kycService.evaluateCustomerKyc(
                userWithoutId, "US", "SPOT", "WEB", false, 0.0
        );
        assertThat(decision2).isNotNull();

        EnterpriseKycProfileDto status = kycService.getEnterpriseKycStatus(userId);
        assertThat(status).isNotNull();
        assertThat(status.userId()).isEqualTo(userId);
    }

    @Test
    @DisplayName("Given static helpers, When calculateTierForLevel and calculateNextReKycDate are evaluated, Then all branches pass")
    void testStaticHelpers() {
        assertThat(KycServiceImpl.calculateTierForLevel(null)).isEqualTo(KycTier.TIER_0_UNVERIFIED);
        assertThat(KycServiceImpl.calculateTierForLevel(KycLevel.LEVEL_1)).isEqualTo(KycTier.TIER_1_BASIC);
        assertThat(KycServiceImpl.calculateTierForLevel(KycLevel.LEVEL_2)).isEqualTo(KycTier.TIER_2_VERIFIED);
        assertThat(KycServiceImpl.calculateTierForLevel(KycLevel.LEVEL_3)).isEqualTo(KycTier.TIER_3_ENHANCED);
        assertThat(KycServiceImpl.calculateTierForLevel(KycLevel.LEVEL_4)).isEqualTo(KycTier.TIER_4_INSTITUTIONAL);
        assertThat(KycServiceImpl.calculateTierForLevel(KycLevel.LEVEL_5)).isEqualTo(KycTier.TIER_4_INSTITUTIONAL);

        assertThat(KycServiceImpl.calculateNextReKycDate(null)).isNotNull();
        assertThat(KycServiceImpl.calculateNextReKycDate(RiskBand.LOW_RISK)).isNotNull();
        assertThat(KycServiceImpl.calculateNextReKycDate(RiskBand.MEDIUM_RISK)).isNotNull();
        assertThat(KycServiceImpl.calculateNextReKycDate(RiskBand.HIGH_RISK)).isNotNull();
        assertThat(KycServiceImpl.calculateNextReKycDate(RiskBand.PROHIBITED)).isNotNull();
    }
}
