package org.oenexa.identity.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.identity.dto.BiometricVerificationDto;
import org.oenexa.identity.dto.BiometricVerificationDtoRequest;
import org.oenexa.identity.repository.fake.InMemoryIdentityVerificationRepos.FakeBiometricVerificationRepository;
import org.oenexa.identity.repository.fake.InMemoryIdentityVerificationRepos.FakeIdentityEventPublisher;
import org.oenexa.identity.service.impl.BiometricVerificationServiceImpl;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BiometricVerificationServiceTest {

    private FakeBiometricVerificationRepository bioRepo;
    private FakeIdentityEventPublisher eventPublisher;
    private BiometricVerificationService bioService;

    @BeforeEach
    void setUp() {
        bioRepo = new FakeBiometricVerificationRepository();
        eventPublisher = new FakeIdentityEventPublisher();
        bioService = new BiometricVerificationServiceImpl(bioRepo, eventPublisher);
    }

    @Test
    @DisplayName("Given valid selfie, active liveness pass, and matching document photo, When verifyBiometrics is called, Then VERIFIED is returned")
    void testVerifyBiometrics_Success() {
        BiometricVerificationDtoRequest request = new BiometricVerificationDtoRequest(
                "cust-bio-1", "valid_clean_selfie_data_base64", "valid_matching_doc_photo_base64", "nod_head", "nod_head"
        );

        BiometricVerificationDto dto = bioService.verifyBiometrics(request);

        assertThat(dto.verificationId()).startsWith("BIO-");
        assertThat(dto.status()).isEqualTo("VERIFIED");
        assertThat(dto.faceDetected()).isTrue();
        assertThat(dto.passiveLivenessPassed()).isTrue();
        assertThat(dto.activeLivenessPassed()).isTrue();
        assertThat(dto.faceMatchSuccess()).isTrue();
        assertThat(dto.deepfakeDetected()).isFalse();

        List<BiometricVerificationDto> list = bioService.getVerificationsByCustomer("cust-bio-1");
        assertThat(list).hasSize(1);
    }

    @Test
    @DisplayName("Given deepfake or spoofed selfie, When verifyBiometrics is called, Then deepfake is detected and REJECTED")
    void testVerifyBiometrics_Deepfake() {
        BiometricVerificationDtoRequest request = new BiometricVerificationDtoRequest(
                "cust-bio-2", "gan_generated_deepfake_face_image", null, null, null
        );

        BiometricVerificationDto dto = bioService.verifyBiometrics(request);

        assertThat(dto.status()).isEqualTo("REJECTED");
        assertThat(dto.deepfakeDetected()).isTrue();
        assertThat(dto.faceMatchSuccess()).isFalse();
    }

    @Test
    @DisplayName("Given short low-quality image or active liveness challenge failure, When verifyBiometrics is called, Then REJECTED")
    void testVerifyBiometrics_LowQualityOrActiveChallengeFailure() {
        // Low quality
        BiometricVerificationDtoRequest lowQualityReq = new BiometricVerificationDtoRequest(
                "cust-bio-3", "short", null, null, null
        );
        BiometricVerificationDto lowQualityDto = bioService.verifyBiometrics(lowQualityReq);
        assertThat(lowQualityDto.faceDetected()).isFalse();
        assertThat(lowQualityDto.status()).isEqualTo("REJECTED");

        // Active challenge mismatch
        BiometricVerificationDtoRequest challengeFailReq = new BiometricVerificationDtoRequest(
                "cust-bio-4", "valid_face_image_base64_data", "doc_photo_base64", "blink_twice", "nod_head"
        );
        BiometricVerificationDto challengeFailDto = bioService.verifyBiometrics(challengeFailReq);
        assertThat(challengeFailDto.activeLivenessPassed()).isFalse();
        assertThat(challengeFailDto.status()).isEqualTo("REJECTED");

        // Photo mismatch
        BiometricVerificationDtoRequest mismatchReq = new BiometricVerificationDtoRequest(
                "cust-bio-5", "valid_face_image_base64_data", "mismatch_person_document_photo", null, null
        );
        BiometricVerificationDto mismatchDto = bioService.verifyBiometrics(mismatchReq);
        assertThat(mismatchDto.faceMatchScore()).isEqualTo(35);
        assertThat(mismatchDto.status()).isEqualTo("REJECTED");

        // Null dates
        bioRepo.autoSetDates = false;
        BiometricVerificationDtoRequest nullDateReq = new BiometricVerificationDtoRequest(
                "cust-bio-nodate", "valid_face_image_base64_data", null, null, null
        );
        BiometricVerificationDto nullDateDto = bioService.verifyBiometrics(nullDateReq);
        assertThat(nullDateDto.createdAt()).isNotNull();
    }
}
