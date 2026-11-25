package org.oenexa.identity.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.IdentityStatus;
import org.oenexa.common.constant.IdentityType;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.identity.dto.*;
import org.oenexa.identity.entity.IdentityEntity;
import org.oenexa.identity.repository.fake.InMemoryIdentityCoreRepos.FakeIdentityGraphRepository;
import org.oenexa.identity.repository.fake.InMemoryIdentityCoreRepos.FakeIdentityRepository;
import org.oenexa.identity.repository.fake.InMemoryIdentityCoreRepos.FakePersonalProfileRepository;
import org.oenexa.identity.repository.fake.InMemoryIdentityVerificationRepos.FakeAddressRepository;
import org.oenexa.identity.repository.fake.InMemoryIdentityVerificationRepos.FakeBiometricVerificationRepository;
import org.oenexa.identity.repository.fake.InMemoryIdentityVerificationRepos.FakeIdentityDocumentRepository;
import org.oenexa.identity.repository.fake.InMemoryIdentityVerificationRepos.FakeIdentityEventPublisher;
import org.oenexa.identity.service.impl.*;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("IdentityManagementService BDD Test Suite")
class IdentityManagementServiceTest {

    private FakeIdentityRepository identityRepo;
    private FakeIdentityGraphRepository graphRepo;
    private IdentityManagementService identityService;
    private PersonalProfileService profileService;
    private AddressService addressService;
    private IdentityDocumentService docService;
    private BiometricVerificationService bioService;

    @BeforeEach
    void setUp() {
        identityRepo = new FakeIdentityRepository();
        graphRepo = new FakeIdentityGraphRepository();
        FakePersonalProfileRepository profileRepo = new FakePersonalProfileRepository();
        FakeAddressRepository addressRepo = new FakeAddressRepository();
        FakeIdentityDocumentRepository docRepo = new FakeIdentityDocumentRepository();
        FakeBiometricVerificationRepository bioRepo = new FakeBiometricVerificationRepository();
        FakeIdentityEventPublisher eventPublisher = new FakeIdentityEventPublisher();

        profileService = new PersonalProfileServiceImpl(profileRepo);
        addressService = new AddressServiceImpl(addressRepo);
        docService = new IdentityDocumentServiceImpl(docRepo, eventPublisher);
        bioService = new BiometricVerificationServiceImpl(bioRepo, eventPublisher);

        identityService = new IdentityManagementServiceImpl(
                identityRepo, graphRepo, profileService, addressService, docService, bioService, eventPublisher);
    }

    @Test
    @DisplayName("Given valid new identity, When createIdentity is called, Then identity is created in PENDING status")
    void testCreateIdentity_Success() {
        IdentityDto dto = identityService.createIdentity(
                new IdentityCreationRequest("cust-1", "PASSPORT-12345", IdentityType.PASSPORT, "USA"));

        assertThat(dto.identityId()).startsWith("ID-");
        assertThat(dto.customerId()).isEqualTo("cust-1");
        assertThat(dto.identityStatus()).isEqualTo(IdentityStatus.PENDING);
        assertThat(dto.confidenceScore()).isEqualTo(90);
        assertThat(dto.riskScore()).isEqualTo(45);
        assertThat(dto.versionNumber()).isEqualTo(1);
    }

    @Test
    @DisplayName("Given existing identity number for different customer, When createIdentity is called, Then duplicate is flagged in graph and rejected")
    void testCreateIdentity_DuplicateFlagged() {
        IdentityEntity existing = new IdentityEntity();
        existing.setIdentityId("ID-ORIG");
        existing.setCustomerId("cust-original");
        existing.setIdentityNumber("DUP-999");
        existing.setCountryCode("USA");
        existing.setIdentityType(IdentityType.NATIONAL_ID);
        existing.setIdentityStatus(IdentityStatus.VERIFIED);
        identityRepo.save(existing);

        IdentityDto dto = identityService.createIdentity(
                new IdentityCreationRequest("cust-attacker", "DUP-999", IdentityType.NATIONAL_ID, "USA"));

        assertThat(dto.identityStatus()).isEqualTo(IdentityStatus.REJECTED);
        assertThat(dto.riskScore()).isEqualTo(850);
        assertThat(dto.confidenceScore()).isEqualTo(15);
        assertThat(graphRepo.storage).hasSize(1);
        assertThat(graphRepo.storage.get(0).getRelationType()).isEqualTo("DUPLICATE_SUSPECT");
    }

    @Test
    @DisplayName("Given existing identity for same customer, When createIdentity is called, Then not flagged as duplicate attack")
    void testCreateIdentity_SameCustomerDuplicate() {
        IdentityCreationRequest req = new IdentityCreationRequest("cust-same", "SAME-123", IdentityType.PASSPORT, "USA");
        identityService.createIdentity(req);

        IdentityDto dto = identityService.createIdentity(req);
        assertThat(dto.identityStatus()).isEqualTo(IdentityStatus.PENDING);
        assertThat(dto.riskScore()).isEqualTo(45);
    }

    @Test
    @DisplayName("Given existing identity, When updated to VERIFIED and REJECTED, Then status updates and events fire")
    void testUpdateIdentity() {
        IdentityDto created = identityService.createIdentity(
                new IdentityCreationRequest("cust-upd", "P-555", IdentityType.PASSPORT, "CAN"));

        IdentityDto updated1 = identityService.updateIdentity(created.identityId(),
                new IdentityUpdateRequest("P-555", IdentityType.PASSPORT, "CAN", IdentityStatus.VERIFIED));
        assertThat(updated1.identityStatus()).isEqualTo(IdentityStatus.VERIFIED);
        assertThat(updated1.versionNumber()).isEqualTo(2);

        IdentityDto updated2 = identityService.updateIdentity(created.identityId(),
                new IdentityUpdateRequest(null, null, null, IdentityStatus.REJECTED));
        assertThat(updated2.identityStatus()).isEqualTo(IdentityStatus.REJECTED);
        assertThat(updated2.versionNumber()).isEqualTo(3);
    }

    @Test
    @DisplayName("Given existing identity, When deleteIdentity is called, Then soft delete timestamp is set")
    void testDeleteIdentity() {
        IdentityDto dto = identityService.createIdentity(
                new IdentityCreationRequest("cust-del", "DEL-1", IdentityType.DRIVING_LICENSE, "GBR"));

        identityService.deleteIdentity(dto.identityId());
        assertThatThrownBy(() -> identityService.getIdentity("NON_EXISTENT")).isInstanceOf(ResourceNotFoundException.class);
        assertThat(identityService.getIdentitiesByCustomer("cust-del")).isEmpty();
    }

    @Test
    @DisplayName("Given customer with all domains, When getCustomerSummary is called, Then complete summary is assembled")
    void testGetCustomerSummary() {
        profileService.saveProfile(new PersonalProfileRequest(
                "cust-sum", "Alice", "Marie", "Smith", "Alice Marie Smith",
                LocalDate.of(1990, 1, 1), "FEMALE", "USA", null, "USA", "New York",
                "SINGLE", "Software Engineer", "EMPLOYED", "USA", "USA", "alice@oenexa.com", "+1234567890"));
        IdentityDto idDto = identityService.createIdentity(
                new IdentityCreationRequest("cust-sum", "SUM-PASSPORT", IdentityType.PASSPORT, "USA"));
        identityService.updateIdentity(idDto.identityId(), new IdentityUpdateRequest(null, null, null, IdentityStatus.VERIFIED));
        addressService.createAddress(new AddressCreationRequest("cust-sum", "123 Wall St", "Suite 400", "10005", "New York", "NY", "USA"));
        docService.uploadDocument(new DocumentUploadDtoRequest(
                idDto.identityId(), "cust-sum", IdentityType.PASSPORT, "SUM-PASSPORT", "USA",
                LocalDate.now().minusYears(1), LocalDate.now().plusYears(9), "s3://vault/sum.enc", null));
        bioService.verifyBiometrics(new BiometricVerificationDtoRequest(
                "cust-sum", "valid_face_image_base64_data", "doc_photo_base64_matching", "blink", "blink"));

        CustomerSummaryDto summary = identityService.getCustomerSummary("cust-sum");

        assertThat(summary.customerId()).isEqualTo("cust-sum");
        assertThat(summary.personalProfile()).isNotNull();
        assertThat(summary.identities()).hasSize(1);
        assertThat(summary.addresses()).hasSize(1);
        assertThat(summary.documents()).hasSize(1);
        assertThat(summary.biometricVerifications()).hasSize(1);
        assertThat(summary.overallStatus()).isEqualTo("VERIFIED");
    }

    @Test
    @DisplayName("Given non-existent identity, When get, update, or delete called, Then ResourceNotFoundException is thrown")
    void testIdentityExceptions_NotFound() {
        assertThatThrownBy(() -> identityService.getIdentity("NON_EXISTENT")).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> identityService.updateIdentity("NON_EXISTENT",
                new IdentityUpdateRequest("N", IdentityType.PASSPORT, "USA", IdentityStatus.VERIFIED)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> identityService.deleteIdentity("NON_EXISTENT")).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given existing identity, When updated with null fields/PENDING/null status, Then preserve or update cleanly")
    void testUpdateIdentity_NullFieldsAndStatuses() {
        IdentityDto created = identityService.createIdentity(
                new IdentityCreationRequest("cust-pnd", "ORIG-NUM", IdentityType.PASSPORT, "USA"));
        IdentityDto updated1 = identityService.updateIdentity(created.identityId(),
                new IdentityUpdateRequest(null, null, null, IdentityStatus.PENDING));
        assertThat(updated1.identityNumber()).isEqualTo("ORIG-NUM");
        assertThat(updated1.identityStatus()).isEqualTo(IdentityStatus.PENDING);

        IdentityDto updated2 = identityService.updateIdentity(created.identityId(),
                new IdentityUpdateRequest("NEW-NUM-2", IdentityType.NATIONAL_ID, "CAN", null));
        assertThat(updated2.identityNumber()).isEqualTo("NEW-NUM-2");
        assertThat(updated2.countryCode()).isEqualTo("CAN");
    }

    @Test
    @DisplayName("Given customer with PENDING identity, no identities, or rejected biometrics, When summary requested, Then overallStatus is PENDING")
    void testGetCustomerSummary_PendingScenarios() {
        profileService.saveProfile(new PersonalProfileRequest(
                "cust-pending-id", "Evan", null, "Wright", "Evan Wright", LocalDate.of(1988, 3, 3),
                "MALE", "USA", null, "USA", "Dallas", "SINGLE", "Teacher", "EMPLOYED", "USA", "USA", "evan@oenexa.com", "+1234"));
        identityService.createIdentity(new IdentityCreationRequest("cust-pending-id", "EVAN-1", IdentityType.PASSPORT, "USA"));
        assertThat(identityService.getCustomerSummary("cust-pending-id").overallStatus()).isEqualTo("PENDING");

        profileService.saveProfile(new PersonalProfileRequest(
                "cust-no-id", "Bob", null, "Jones", "Bob Jones", LocalDate.of(1988, 3, 3),
                "MALE", "USA", null, "USA", "Dallas", "SINGLE", "Teacher", "EMPLOYED", "USA", "USA", "bob@oenexa.com", "+1234"));
        CustomerSummaryDto summary1 = identityService.getCustomerSummary("cust-no-id");
        assertThat(summary1.identities()).isEmpty();
        assertThat(summary1.overallStatus()).isEqualTo("PENDING");
        assertThat(summary1.overallIdentityScore()).isEqualTo(80);

        profileService.saveProfile(new PersonalProfileRequest(
                "cust-unver-bio", "Carl", null, "Vance", "Carl Vance", LocalDate.of(1988, 3, 3),
                "MALE", "USA", null, "USA", "Dallas", "SINGLE", "Teacher", "EMPLOYED", "USA", "USA", "carl@oenexa.com", "+1234"));
        IdentityDto id = identityService.createIdentity(new IdentityCreationRequest("cust-unver-bio", "CARL-1", IdentityType.PASSPORT, "USA"));
        identityService.updateIdentity(id.identityId(), new IdentityUpdateRequest(null, null, null, IdentityStatus.VERIFIED));
        bioService.verifyBiometrics(new BiometricVerificationDtoRequest("cust-unver-bio", "deepfake_spoof", null, null, null));
        assertThat(identityService.getCustomerSummary("cust-unver-bio").overallStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("Given identity with null dates, When getIdentity called, Then default timestamps are populated")
    void testNullTimestamps() {
        identityRepo.autoSetDates = false;
        IdentityEntity entity = new IdentityEntity();
        entity.setIdentityId("ID-NO-DATES");
        entity.setCustomerId("cust-no-dates");
        entity.setIdentityNumber("NUM-NODATE");
        entity.setIdentityType(IdentityType.NATIONAL_ID);
        entity.setIdentityStatus(IdentityStatus.PENDING);
        entity.setCountryCode("USA");
        identityRepo.save(entity);

        IdentityDto dto = identityService.getIdentity("ID-NO-DATES");
        assertThat(dto.createdAt()).isNotNull();
        assertThat(dto.updatedAt()).isNotNull();
    }
}
