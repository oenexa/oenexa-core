package org.oenexa.kyc.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.kyc.config.TestKafkaConfig;
import org.oenexa.kyc.dto.request.RealTier1SubmissionRequest;
import org.oenexa.kyc.dto.request.RealTier2SubmissionRequest;
import org.oenexa.kyc.dto.request.RealTier3SubmissionRequest;
import org.oenexa.kyc.dto.response.RealKycOverviewDto;
import org.oenexa.kyc.entity.KycStatus;
import org.oenexa.kyc.entity.KycTier;
import org.oenexa.kyc.repository.*;
import org.oenexa.kyc.service.impl.KycMapper;
import org.oenexa.kyc.service.impl.KycServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@DisplayName("KycTierOnboarding Integration Test Suite")
class KycTierOnboardingTest {

    @Autowired
    private KycServiceImpl kycService;

    @Autowired
    private KycMapper kycMapper;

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
    @DisplayName("Given valid Tier 1 submission, When submitTier1 is invoked, Then profile is upgraded to TIER_1_BASIC")
    void testSubmitTier1_Success() {
        // Given
        UUID userId = UUID.randomUUID();
        RealTier1SubmissionRequest request = new RealTier1SubmissionRequest(
                "John", "Doe", "   ", LocalDate.of(1995, 5, 20), "MALE",
                "US", "100 Pine St", "San Francisco", "CA", "94111", "US", "SSN-123456789", "TAX-987654"
        );

        // When
        RealKycOverviewDto overview = kycService.submitTier1(userId, request);

        // Then
        assertThat(overview).isNotNull();
        assertThat(overview.userId()).isEqualTo(userId);
        assertThat(overview.currentTier()).isEqualTo(KycTier.TIER_1_BASIC);
        assertThat(overview.dailyLimit()).isEqualByComparingTo(KycTier.TIER_1_BASIC.getDailyLimit());
        assertThat(overview.tier1Completed()).isTrue();
        assertThat(overview.legalName()).isEqualTo("John Doe");
    }

    @Test
    @DisplayName("Given underage user (<18), When submitTier1 is invoked, Then IllegalArgumentException is thrown")
    void testSubmitTier1_Underage_ShouldThrow() {
        UUID userId = UUID.randomUUID();
        RealTier1SubmissionRequest request = new RealTier1SubmissionRequest(
                "Young", "Trader", "Young Trader", LocalDate.now().minusYears(16), "MALE",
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
                "Alice", "Wonderland", "Alice Wonderland", LocalDate.of(1992, 3, 15), "FEMALE",
                "GB", "10 Downing St", "London", "England", "SW1A 2AA", "GB", "GB-NIN-98765", null
        );
        kycService.submitTier1(userId, tier1);

        RealTier2SubmissionRequest tier2 = new RealTier2SubmissionRequest(
                "PASSPORT", "GB12345678", "GB", LocalDate.now().plusYears(5),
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
                "PASSPORT", "EXPIRED123", "US", LocalDate.now().minusDays(10),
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
                "Vladimir", "Putin", "Vladimir Putin", LocalDate.of(1952, 10, 7), "MALE",
                "RU", "Kremlin", "Moscow", "Moscow", "101000", "RU", "RU-P-001", null
        );
        kycService.submitTier1(userId, tier1);

        RealTier2SubmissionRequest tier2 = new RealTier2SubmissionRequest(
                "PASSPORT", "RU-SDGT-999", "RU", LocalDate.now().plusYears(3),
                "front.jpg", null, "selfie.jpg", 95, 95, null
        );

        RealKycOverviewDto overview = kycService.submitTier2(userId, tier2);

        assertThat(overview.status()).isEqualTo(KycStatus.REJECTED);
        assertThat(overview.currentTier()).isEqualTo(KycTier.TIER_0_UNVERIFIED);
        assertThat(overview.sanctionsCleared()).isFalse();
        assertThat(overview.rejectionReason()).isEqualTo("SANCTIONS_REGULATORY_PROHIBITION");
    }

    @Test
    @DisplayName("Given PEP applicant in Tier 2 and Tier 3 before verification, When evaluated, Then manual review is triggered and tier remains unupgraded")
    void testSubmitTier2_PepManualReview_AndTier3WithoutTier2() {
        // Given
        UUID userId = UUID.randomUUID();
        kycService.submitTier1(userId, new RealTier1SubmissionRequest(
                "Emmanuel", "Macron", null, null, "MALE",
                "FR", "55 Rue du Faubourg", "Paris", "IDF", "75008", "FR", "FR-ID-1", null
        ));

        // When - Tier 2 with PEP name and null scores triggers manual review
        RealKycOverviewDto tier2Overview = kycService.submitTier2(userId, new RealTier2SubmissionRequest(
                "ADDRESS_PROOF", "FR-123", "FR", null,
                "front.pdf", null, "selfie.jpg", null, null, null
        ));

        // Then
        assertThat(tier2Overview.status()).isEqualTo(KycStatus.IN_REVIEW);

        // When - Tier 3 submitted before Tier 2 approval keeps tier below TIER_3_ENHANCED
        RealKycOverviewDto tier3Overview = kycService.submitTier3(userId, new RealTier3SubmissionRequest(
                "UTILITY_BILL", "https://storage.oenexa.com/kyc/bill.pdf",
                LocalDate.now().minusDays(5), "Paris"
        ));
        assertThat(tier3Overview.currentTier()).isEqualTo(KycTier.TIER_1_BASIC);
        assertThat(kycMapper.mapDocumentType(null).name()).isEqualTo("PASSPORT");
        assertThat(kycMapper.mapDocumentType("OTHER").name()).isEqualTo("NATIONAL_ID");
    }

    @Test
    @DisplayName("Given Tier 2 verified user submits Proof of Address, When submitTier3 is invoked, Then upgraded to TIER_3_ENHANCED")
    void testSubmitTier3_ProofOfAddress_Success() {
        UUID userId = UUID.randomUUID();
        RealTier1SubmissionRequest tier1 = new RealTier1SubmissionRequest(
                "Charlie", "Brown", "Charlie Brown", LocalDate.of(1990, 8, 12), "MALE",
                "US", "742 Evergreen Terrace", "Springfield", "OR", "97477", "US", "SSN-5555", null
        );
        kycService.submitTier1(userId, tier1);

        RealTier2SubmissionRequest tier2 = new RealTier2SubmissionRequest(
                "DRIVERS_LICENSE", "DL-987654", "US", LocalDate.now().plusYears(4),
                "dl-front.jpg", "dl-back.jpg", "selfie.jpg", 95, 94, null
        );
        kycService.submitTier2(userId, tier2);

        RealTier3SubmissionRequest tier3 = new RealTier3SubmissionRequest(
                "UTILITY_BILL", "https://storage.oenexa.com/kyc/docs/electric-bill.pdf",
                LocalDate.now().minusDays(15), "742 Evergreen Terrace"
        );

        RealKycOverviewDto overview = kycService.submitTier3(userId, tier3);

        assertThat(overview.currentTier()).isEqualTo(KycTier.TIER_3_ENHANCED);
        assertThat(overview.dailyLimit()).isEqualByComparingTo(KycTier.TIER_3_ENHANCED.getDailyLimit());
        assertThat(overview.tier3Completed()).isTrue();
    }
}
