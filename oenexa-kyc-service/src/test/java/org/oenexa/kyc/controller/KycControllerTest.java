package org.oenexa.kyc.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.KycLevel;
import org.oenexa.common.constant.SourceOfFundsType;
import org.oenexa.common.constant.SourceOfWealthType;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.kyc.config.TestKafkaConfig;
import org.oenexa.kyc.dto.request.*;
import org.oenexa.kyc.dto.response.*;
import org.oenexa.kyc.entity.DocumentType;
import org.oenexa.kyc.entity.DueDiligenceType;
import org.oenexa.kyc.entity.KycStatus;
import org.oenexa.kyc.entity.KycTier;
import org.oenexa.kyc.repository.DocumentRepository;
import org.oenexa.kyc.repository.KycProfileRepository;
import org.oenexa.kyc.support.InMemoryMultipartFile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@DisplayName("KycController Integration Test Suite")
public class KycControllerTest {

    @Autowired
    private KycController kycController;

    @Autowired
    private KycProfileRepository kycProfileRepository;

    @Autowired
    private DocumentRepository documentRepository;

    private UUID testUserId;

    @BeforeEach
    void setUp() {
        documentRepository.deleteAll();
        kycProfileRepository.deleteAll();

        testUserId = UUID.randomUUID();
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                testUserId.toString(),
                "password",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        documentRepository.deleteAll();
        kycProfileRepository.deleteAll();
    }

    private void authenticateAs(UUID userId, String role) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                userId.toString(),
                "password",
                List.of(new SimpleGrantedAuthority(role))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("Given authenticated user, When getKycStatus is invoked, Then return 200 OK with PENDING status and TIER_0_UNVERIFIED")
    void testGetKycStatus() {
        ResponseEntity<ApiResponse<KycProfileDto>> response = kycController.getKycStatus();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        KycProfileDto data = response.getBody().getData();
        assertThat(data).isNotNull();
        assertThat(data.userId()).isEqualTo(testUserId);
        assertThat(data.status()).isEqualTo(KycStatus.PENDING);
        assertThat(data.currentTier()).isEqualTo(KycTier.TIER_0_UNVERIFIED);
    }

    @Test
    @DisplayName("Given target user ID or current auth, When getEnterpriseKycStatus is invoked, Then enforce IDOR protection for non-admins")
    void testGetEnterpriseKycStatus() {
        // Without targetUserId (uses authenticated user)
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp1 = kycController.getEnterpriseKycStatus(null);
        assertThat(resp1.getStatusCode().value()).isEqualTo(200);
        assertThat(resp1.getBody().getData().userId()).isEqualTo(testUserId);

        // Same explicit userId succeeds for user
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> ownResp = kycController.getEnterpriseKycStatus(testUserId);
        assertThat(ownResp.getBody().getData().userId()).isEqualTo(testUserId);

        // Non-admin querying another userId is rejected
        UUID explicitId = UUID.randomUUID();
        assertThatThrownBy(() -> kycController.getEnterpriseKycStatus(explicitId))
                .isInstanceOf(AccessDeniedException.class);

        // Admin querying another userId succeeds
        authenticateAs(UUID.randomUUID(), "ROLE_ADMIN");
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp2 = kycController.getEnterpriseKycStatus(explicitId);
        assertThat(resp2.getStatusCode().value()).isEqualTo(200);
        assertThat(resp2.getBody().getData().userId()).isEqualTo(explicitId);
    }

    @Test
    @DisplayName("Given initializeKyc request, When called with or without body, Then initialize profile")
    void testInitializeKyc() {
        // With request
        KycStartRequest req = new KycStartRequest(KycLevel.LEVEL_2, KycTier.TIER_2_VERIFIED, DueDiligenceType.CDD);
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp1 = kycController.initializeKyc(req);
        assertThat(resp1.getStatusCode().value()).isEqualTo(200);
        assertThat(resp1.getBody().getData().kycLevel()).isEqualTo(KycLevel.LEVEL_2);

        // With null request (defaults)
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp2 = kycController.initializeKyc(null);
        assertThat(resp2.getStatusCode().value()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given startKyc request, When POST /api/v1/kyc/start is invoked, Then return 200 OK with started level")
    void testStartKyc() {
        KycStartRequest req = new KycStartRequest(KycLevel.LEVEL_3, KycTier.TIER_3_ENHANCED, DueDiligenceType.EDD);
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp = kycController.startKyc(req);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody().getData().kycLevel()).isEqualTo(KycLevel.LEVEL_3);
    }

    @Test
    @DisplayName("Given user profile, When submitKyc is called, Then transition profile to IN_REVIEW")
    void testSubmitKyc() {
        kycController.getKycStatus(); // create profile first
        SubmitKycRequest request = new SubmitKycRequest("Documents attached");
        ResponseEntity<ApiResponse<KycProfileDto>> response = kycController.submitKyc(request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        KycProfileDto data = response.getBody().getData();
        assertThat(data).isNotNull();
        assertThat(data.status()).isEqualTo(KycStatus.IN_REVIEW);
    }

    @Test
    @DisplayName("Given enterprise submit request, When submitEnterpriseKyc is called, Then evaluate and return 200 OK")
    void testSubmitEnterpriseKyc() {
        kycController.getKycStatus(); // create profile first
        KycSubmitDtoRequest request = new KycSubmitDtoRequest(
                "789 Broadway", "New York", "NY", "10003", "US", "USA", "ID-ENTERPRISE", "TAX-ENT",
                SourceOfFundsType.BUSINESS, new BigDecimal("250000.00"), "Startup LLC", "Founder",
                SourceOfWealthType.BUSINESS_OWNERSHIP, new BigDecimal("1000000.00"), "Equity sale", "None"
        );
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> response = kycController.submitEnterpriseKyc(request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody().getData()).isNotNull();
    }

    @Test
    @DisplayName("Given approve request, When approveKyc is called by admin, Then profile transitions to VERIFIED")
    void testApproveKyc() {
        kycController.getKycStatus(); // create profile first
        authenticateAs(testUserId, "ROLE_ADMIN");

        // Without targetUserId
        KycApprovalRequest req = new KycApprovalRequest("COMPLIANCE-OFFICER-1", "Verified documents", KycTier.TIER_2_VERIFIED, KycLevel.LEVEL_2);
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp1 = kycController.approveKyc(null, req);
        assertThat(resp1.getStatusCode().value()).isEqualTo(200);
        assertThat(resp1.getBody().getData().status()).isEqualTo(KycStatus.VERIFIED);

        // With targetUserId
        UUID otherUser = UUID.randomUUID();
        kycController.getEnterpriseKycStatus(otherUser);
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp2 = kycController.approveKyc(otherUser, req);
        assertThat(resp2.getStatusCode().value()).isEqualTo(200);
        assertThat(resp2.getBody().getData().userId()).isEqualTo(otherUser);
    }

    @Test
    @DisplayName("Given reject request, When rejectKyc is called by admin, Then profile transitions to REJECTED")
    void testRejectKyc() {
        kycController.getKycStatus(); // create profile first
        authenticateAs(testUserId, "ROLE_ADMIN");

        KycRejectionRequest req = new KycRejectionRequest("COMPLIANCE-OFFICER-1", "Invalid ID", "BAD_DOC");
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp = kycController.rejectKyc(null, req);
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody().getData().status()).isEqualTo(KycStatus.REJECTED);

        UUID otherUser = UUID.randomUUID();
        kycController.getEnterpriseKycStatus(otherUser);
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp2 = kycController.rejectKyc(otherUser, req);
        assertThat(resp2.getStatusCode().value()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given review request, When reviewKyc is called by admin, Then profile review status is updated")
    void testReviewKyc() {
        kycController.getKycStatus(); // create profile first
        authenticateAs(testUserId, "ROLE_ADMIN");

        KycReviewDtoRequest req = new KycReviewDtoRequest("COMPLIANCE-OFFICER-1", "Periodic review", DueDiligenceType.ODD, true);
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp = kycController.reviewKyc(null, req);
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody().getData().status()).isEqualTo(KycStatus.RE_KYC_REQUIRED);

        UUID otherUser = UUID.randomUUID();
        kycController.getEnterpriseKycStatus(otherUser);
        ResponseEntity<ApiResponse<EnterpriseKycProfileDto>> resp2 = kycController.reviewKyc(otherUser, req);
        assertThat(resp2.getStatusCode().value()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given valid file and document type, When uploadDocument is called, Then store and return DocumentDto in ApiResponse")
    void testUploadDocument() {
        kycController.getKycStatus(); // create profile first
        InMemoryMultipartFile file = new InMemoryMultipartFile("file", "license.png", "image/png", "license data");
        ResponseEntity<ApiResponse<DocumentDto>> response = kycController.uploadDocument(DocumentType.DRIVERS_LICENSE, file);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        DocumentDto data = response.getBody().getData();
        assertThat(data).isNotNull();
        assertThat(data.documentType()).isEqualTo(DocumentType.DRIVERS_LICENSE);
        assertThat(data.documentUrl()).isNotBlank();
    }

    @Test
    @DisplayName("Given admin review with VERIFIED status, When adminReview is called by admin, Then upgrade tier to TIER_1_BASIC and return 200 OK")
    void testAdminReview_Approved() {
        kycController.getKycStatus(); // create profile first
        authenticateAs(testUserId, "ROLE_ADMIN");
        AdminReviewRequest reviewRequest = new AdminReviewRequest(KycStatus.VERIFIED, null);
        ResponseEntity<ApiResponse<KycProfileDto>> response = kycController.adminReview(testUserId, reviewRequest);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        KycProfileDto data = response.getBody().getData();
        assertThat(data).isNotNull();
        assertThat(data.status()).isEqualTo(KycStatus.VERIFIED);
        assertThat(data.currentTier()).isEqualTo(KycTier.TIER_1_BASIC);
        assertThat(data.dailyLimit()).isGreaterThan(java.math.BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Given admin review with REJECTED status, When adminReview is called by admin, Then set rejection reason and keep TIER_0_UNVERIFIED")
    void testAdminReview_Rejected() {
        kycController.getKycStatus(); // create profile first
        authenticateAs(testUserId, "ROLE_ADMIN");
        AdminReviewRequest reviewRequest = new AdminReviewRequest(KycStatus.REJECTED, "Invalid passport photo");
        ResponseEntity<ApiResponse<KycProfileDto>> response = kycController.adminReview(testUserId, reviewRequest);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        KycProfileDto data = response.getBody().getData();
        assertThat(data).isNotNull();
        assertThat(data.status()).isEqualTo(KycStatus.REJECTED);
        assertThat(data.currentTier()).isEqualTo(KycTier.TIER_0_UNVERIFIED);
        assertThat(data.rejectionReason()).isEqualTo("Invalid passport photo");
    }

    @Test
    @DisplayName("When getTiers is invoked, Then return all KYC compliance tiers and limits")
    void testGetTiers() {
        ResponseEntity<ApiResponse<List<KycTierInfoDto>>> response = kycController.getTiers();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData()).hasSize(5);
    }

    @Test
    @DisplayName("When getRealKycOverview is invoked, Then return 200 OK with overview structure")
    void testGetRealKycOverview() {
        ResponseEntity<ApiResponse<RealKycOverviewDto>> response = kycController.getRealKycOverview(null);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().userId()).isEqualTo(testUserId);
    }

    @Test
    @DisplayName("When submitTier1 is invoked, Then return 200 OK with TIER_1_BASIC")
    void testSubmitTier1Endpoint() {
        RealTier1SubmissionRequest request = new RealTier1SubmissionRequest(
                "Jane", "Doe", "Jane Doe", java.time.LocalDate.of(1996, 7, 20), "FEMALE",
                "US", "200 Broadway", "New York", "NY", "10001", "US", "SSN-JANE-1", "TAX-JANE"
        );

        ResponseEntity<ApiResponse<RealKycOverviewDto>> response = kycController.submitTier1(null, request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody().getData().currentTier()).isEqualTo(KycTier.TIER_1_BASIC);
        assertThat(response.getBody().getData().tier1Completed()).isTrue();
    }

    @Test
    @DisplayName("When submitTier2 is invoked, Then return 200 OK and auto-evaluate to TIER_2_VERIFIED")
    void testSubmitTier2Endpoint() {
        RealTier1SubmissionRequest req1 = new RealTier1SubmissionRequest(
                "Bob", "Builder", "Bob Builder", java.time.LocalDate.of(1990, 4, 10), "MALE",
                "US", "300 Elm St", "Austin", "TX", "73301", "US", "SSN-BOB", null
        );
        kycController.submitTier1(null, req1);

        RealTier2SubmissionRequest req2 = new RealTier2SubmissionRequest(
                "PASSPORT", "US-BOB-99", "US", java.time.LocalDate.now().plusYears(4),
                "https://storage.oenexa.com/kyc/bob-front.jpg", null,
                "https://storage.oenexa.com/kyc/bob-selfie.jpg", 95, 94, null
        );

        ResponseEntity<ApiResponse<RealKycOverviewDto>> response = kycController.submitTier2(null, req2);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody().getData().currentTier()).isEqualTo(KycTier.TIER_2_VERIFIED);
        assertThat(response.getBody().getData().status()).isEqualTo(KycStatus.VERIFIED);
    }

    @Test
    @DisplayName("When submitTier3 is invoked, Then return 200 OK and upgrade to TIER_3_ENHANCED")
    void testSubmitTier3Endpoint() {
        RealTier1SubmissionRequest req1 = new RealTier1SubmissionRequest(
                "Diana", "Prince", "Diana Prince", java.time.LocalDate.of(1985, 11, 2), "FEMALE",
                "US", "Gateway City", "Gateway", "CA", "90210", "US", "SSN-DIANA", null
        );
        kycController.submitTier1(null, req1);

        RealTier2SubmissionRequest req2 = new RealTier2SubmissionRequest(
                "NATIONAL_ID", "ID-DIANA-1", "US", java.time.LocalDate.now().plusYears(3),
                "front.png", "back.png", "selfie.png", 96, 95, null
        );
        kycController.submitTier2(null, req2);

        RealTier3SubmissionRequest req3 = new RealTier3SubmissionRequest(
                "BANK_STATEMENT", "https://storage.oenexa.com/kyc/bank-statement.pdf",
                java.time.LocalDate.now().minusDays(20), "Gateway City"
        );

        ResponseEntity<ApiResponse<RealKycOverviewDto>> response = kycController.submitTier3(null, req3);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody().getData().currentTier()).isEqualTo(KycTier.TIER_3_ENHANCED);
    }
}
