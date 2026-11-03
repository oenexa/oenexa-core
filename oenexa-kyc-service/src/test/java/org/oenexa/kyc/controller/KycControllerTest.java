package org.oenexa.kyc.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.kyc.config.TestKafkaConfig;
import org.oenexa.kyc.dto.request.AdminReviewRequest;
import org.oenexa.kyc.dto.request.SubmitKycRequest;
import org.oenexa.kyc.dto.response.DocumentDto;
import org.oenexa.kyc.dto.response.KycProfileDto;
import org.oenexa.kyc.dto.response.KycTierInfoDto;
import org.oenexa.kyc.entity.DocumentType;
import org.oenexa.kyc.entity.KycStatus;
import org.oenexa.kyc.entity.KycTier;
import org.oenexa.kyc.repository.DocumentRepository;
import org.oenexa.kyc.repository.KycProfileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@DisplayName("KycController Test Suite - Zero Mockito")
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
    @DisplayName("Given valid file and document type, When uploadDocument is called, Then store and return DocumentDto in ApiResponse")
    void testUploadDocument() {
        kycController.getKycStatus(); // create profile first
        MockMultipartFile file = new MockMultipartFile("file", "license.png", "image/png", "license data".getBytes());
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
    @DisplayName("Given admin review with VERIFIED status, When adminReview is called, Then upgrade tier to TIER_1_BASIC and return 200 OK")
    void testAdminReview_Approved() {
        kycController.getKycStatus(); // create profile first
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
    @DisplayName("Given admin review with REJECTED status, When adminReview is called, Then set rejection reason and keep TIER_0_UNVERIFIED")
    void testAdminReview_Rejected() {
        kycController.getKycStatus(); // create profile first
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
}
