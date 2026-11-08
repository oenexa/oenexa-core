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
import org.oenexa.kyc.dto.response.*;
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

    @Test
    @DisplayName("Given valid Tier 1 submission, When submitTier1 is invoked, Then profile is upgraded to TIER_1_BASIC")
    void testSubmitTier1_Success() {
        UUID userId = UUID.randomUUID();
        RealTier1SubmissionRequest request = new RealTier1SubmissionRequest(
                "John", "Doe", "Johnathan Doe", java.time.LocalDate.of(1995, 5, 20), "MALE",
                "US", "100 Pine St", "San Francisco", "CA", "94111", "US", "SSN-123456789", "TAX-987654"
        );

        RealKycOverviewDto overview = kycService.submitTier1(userId, request);

        assertThat(overview).isNotNull();
        assertThat(overview.userId()).isEqualTo(userId);
        assertThat(overview.currentTier()).isEqualTo(KycTier.TIER_1_BASIC);
        assertThat(overview.dailyLimit()).isEqualByComparingTo(KycTier.TIER_1_BASIC.getDailyLimit());
        assertThat(overview.tier1Completed()).isTrue();
        assertThat(overview.legalName()).isEqualTo("Johnathan Doe");
    }

    @Test
    @DisplayName("Given underage user (<18), When submitTier1 is invoked, Then IllegalArgumentException is thrown")
    void testSubmitTier1_Underage_ShouldThrow() {
        UUID userId = UUID.randomUUID();
        RealTier1SubmissionRequest request = new RealTier1SubmissionRequest(
                "Young", "Trader", "Young Trader", java.time.LocalDate.now().minusYears(16), "MALE",
                "US", "100 Pine St", "San Francisco", "CA", "94111", "US", "SSN-UNDERAGE", null
        );

        assertThatThrownBy(() -> kycService.submitTier1(userId, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("18 years old");
    }

    @Test
    @DisplayName("Given clean user with valid passport and biometric selfie, When submitTier2 is evaluated, Then AUTO_APPROVE upgrades to TIER_2_VERIFIED")
    void testSubmitTier2_Success_AutoApprove() {
        UUID userId = UUID.randomUUID();
        RealTier1SubmissionRequest tier1 = new RealTier1SubmissionRequest(
                "Alice", "Wonderland", "Alice Wonderland", java.time.LocalDate.of(1992, 3, 15), "FEMALE",
                "GB", "10 Downing St", "London", "England", "SW1A 2AA", "GB", "GB-NIN-98765", null
        );
        kycService.submitTier1(userId, tier1);

        RealTier2SubmissionRequest tier2 = new RealTier2SubmissionRequest(
                "PASSPORT", "GB12345678", "GB", java.time.LocalDate.now().plusYears(5),
                "https://storage.oenexa.com/kyc/docs/passport-front.jpg",
                "https://storage.oenexa.com/kyc/docs/passport-back.jpg",
                "https://storage.oenexa.com/kyc/selfies/alice-selfie.jpg",
                98, 96, "P<GBRWONDERLAND<<ALICE<<<<<<<<<<<<<<<<<<<"
        );

        RealKycOverviewDto overview = kycService.submitTier2(userId, tier2);

        assertThat(overview).isNotNull();
        assertThat(overview.currentTier()).isEqualTo(KycTier.TIER_2_VERIFIED);
        assertThat(overview.status()).isEqualTo(KycStatus.VERIFIED);
        assertThat(overview.dailyLimit()).isEqualByComparingTo(KycTier.TIER_2_VERIFIED.getDailyLimit());
        assertThat(overview.tier2Completed()).isTrue();
        assertThat(overview.biometricVerified()).isTrue();
        assertThat(overview.sanctionsCleared()).isTrue();
        assertThat(overview.pepCleared()).isTrue();
    }

    @Test
    @DisplayName("Given expired document in Tier 2, When submitTier2 is invoked, Then IllegalArgumentException is thrown")
    void testSubmitTier2_ExpiredDocument_ShouldThrow() {
        UUID userId = UUID.randomUUID();
        RealTier2SubmissionRequest tier2 = new RealTier2SubmissionRequest(
                "PASSPORT", "EXPIRED123", "US", java.time.LocalDate.now().minusDays(10),
                "front.jpg", null, "selfie.jpg", 95, 95, null
        );

        assertThatThrownBy(() -> kycService.submitTier2(userId, tier2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expired");
    }

    @Test
    @DisplayName("Given sanctioned person legal name in Tier 2, When submitTier2 is evaluated, Then AUTO_REJECT and status is REJECTED")
    void testSubmitTier2_SanctionedPerson_AutoReject() {
        UUID userId = UUID.randomUUID();
        RealTier1SubmissionRequest tier1 = new RealTier1SubmissionRequest(
                "Vladimir", "Putin", "Vladimir Putin", java.time.LocalDate.of(1952, 10, 7), "MALE",
                "RU", "Kremlin", "Moscow", "Moscow", "101000", "RU", "RU-P-001", null
        );
        kycService.submitTier1(userId, tier1);

        RealTier2SubmissionRequest tier2 = new RealTier2SubmissionRequest(
                "PASSPORT", "RU-SDGT-999", "RU", java.time.LocalDate.now().plusYears(3),
                "front.jpg", null, "selfie.jpg", 95, 95, null
        );

        RealKycOverviewDto overview = kycService.submitTier2(userId, tier2);

        assertThat(overview.status()).isEqualTo(KycStatus.REJECTED);
        assertThat(overview.currentTier()).isEqualTo(KycTier.TIER_0_UNVERIFIED);
        assertThat(overview.sanctionsCleared()).isFalse();
        assertThat(overview.rejectionReason()).isEqualTo("SANCTIONS_REGULATORY_PROHIBITION");
    }

    @Test
    @DisplayName("Given Tier 2 verified user submits Proof of Address, When submitTier3 is invoked, Then upgraded to TIER_3_ENHANCED (/day)")
    void testSubmitTier3_ProofOfAddress_Success() {
        UUID userId = UUID.randomUUID();
        RealTier1SubmissionRequest tier1 = new RealTier1SubmissionRequest(
                "Charlie", "Brown", "Charlie Brown", java.time.LocalDate.of(1990, 8, 12), "MALE",
                "US", "742 Evergreen Terrace", "Springfield", "OR", "97477", "US", "SSN-5555", null
        );
        kycService.submitTier1(userId, tier1);

        RealTier2SubmissionRequest tier2 = new RealTier2SubmissionRequest(
                "DRIVERS_LICENSE", "DL-987654", "US", java.time.LocalDate.now().plusYears(4),
                "dl-front.jpg", "dl-back.jpg", "selfie.jpg", 95, 94, null
        );
        kycService.submitTier2(userId, tier2);

        RealTier3SubmissionRequest tier3 = new RealTier3SubmissionRequest(
                "UTILITY_BILL", "https://storage.oenexa.com/kyc/docs/electric-bill.pdf",
                java.time.LocalDate.now().minusDays(15), "742 Evergreen Terrace"
        );

        RealKycOverviewDto overview = kycService.submitTier3(userId, tier3);

        assertThat(overview.currentTier()).isEqualTo(KycTier.TIER_3_ENHANCED);
        assertThat(overview.dailyLimit()).isEqualByComparingTo(KycTier.TIER_3_ENHANCED.getDailyLimit());
        assertThat(overview.tier3Completed()).isTrue();
    }
}
