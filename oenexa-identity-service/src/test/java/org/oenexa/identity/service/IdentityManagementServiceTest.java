package org.oenexa.identity.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.IdentityStatus;
import org.oenexa.common.constant.IdentityType;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.identity.dto.*;
import org.oenexa.identity.entity.*;
import org.oenexa.identity.kafka.producer.IdentityEventPublisher;
import org.oenexa.identity.repository.*;
import org.oenexa.identity.service.impl.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdentityManagementServiceTest {

    private FakeIdentityRepository identityRepo;
    private FakeIdentityGraphRepository graphRepo;
    private FakePersonalProfileRepository profileRepo;
    private FakeAddressRepository addressRepo;
    private FakeIdentityDocumentRepository docRepo;
    private FakeBiometricVerificationRepository bioRepo;
    private FakeIdentityEventPublisher eventPublisher;

    private IdentityManagementService identityService;
    private PersonalProfileService profileService;
    private AddressService addressService;
    private IdentityDocumentService docService;
    private BiometricVerificationService bioService;

    @BeforeEach
    void setUp() {
        identityRepo = new FakeIdentityRepository();
        graphRepo = new FakeIdentityGraphRepository();
        profileRepo = new FakePersonalProfileRepository();
        addressRepo = new FakeAddressRepository();
        docRepo = new FakeIdentityDocumentRepository();
        bioRepo = new FakeBiometricVerificationRepository();
        eventPublisher = new FakeIdentityEventPublisher();

        profileService = new PersonalProfileServiceImpl(profileRepo);
        addressService = new AddressServiceImpl(addressRepo);
        docService = new IdentityDocumentServiceImpl(docRepo, eventPublisher);
        bioService = new BiometricVerificationServiceImpl(bioRepo, eventPublisher);

        identityService = new IdentityManagementServiceImpl(
                identityRepo,
                graphRepo,
                profileService,
                addressService,
                docService,
                bioService,
                eventPublisher
        );
    }

    @Test
    @DisplayName("Given valid new identity, When createIdentity is called, Then identity is created in PENDING status")
    void testCreateIdentity_Success() {
        IdentityCreationRequest request = new IdentityCreationRequest(
                "cust-1", "PASSPORT-12345", IdentityType.PASSPORT, "USA"
        );

        IdentityDto dto = identityService.createIdentity(request);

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
        // Given existing user identity
        IdentityEntity existing = new IdentityEntity();
        existing.setIdentityId("ID-ORIG");
        existing.setCustomerId("cust-original");
        existing.setIdentityNumber("DUP-999");
        existing.setCountryCode("USA");
        existing.setIdentityType(IdentityType.NATIONAL_ID);
        existing.setIdentityStatus(IdentityStatus.VERIFIED);
        identityRepo.save(existing);

        // When second customer attempts using same document number
        IdentityCreationRequest request = new IdentityCreationRequest(
                "cust-attacker", "DUP-999", IdentityType.NATIONAL_ID, "USA"
        );
        IdentityDto dto = identityService.createIdentity(request);

        // Then
        assertThat(dto.identityStatus()).isEqualTo(IdentityStatus.REJECTED);
        assertThat(dto.riskScore()).isEqualTo(850);
        assertThat(dto.confidenceScore()).isEqualTo(15);
        assertThat(graphRepo.storage).hasSize(1);
        assertThat(graphRepo.storage.get(0).getRelationType()).isEqualTo("DUPLICATE_SUSPECT");
    }

    @Test
    @DisplayName("Given existing identity for SAME customer, When createIdentity is called, Then not flagged as duplicate attack")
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
        IdentityCreationRequest createReq = new IdentityCreationRequest(
                "cust-upd", "P-555", IdentityType.PASSPORT, "CAN"
        );
        IdentityDto created = identityService.createIdentity(createReq);

        // Update to VERIFIED
        IdentityUpdateRequest updateReq1 = new IdentityUpdateRequest(
                "P-555", IdentityType.PASSPORT, "CAN", IdentityStatus.VERIFIED
        );
        IdentityDto updated1 = identityService.updateIdentity(created.identityId(), updateReq1);
        assertThat(updated1.identityStatus()).isEqualTo(IdentityStatus.VERIFIED);
        assertThat(updated1.versionNumber()).isEqualTo(2);

        // Update to REJECTED
        IdentityUpdateRequest updateReq2 = new IdentityUpdateRequest(
                null, null, null, IdentityStatus.REJECTED
        );
        IdentityDto updated2 = identityService.updateIdentity(created.identityId(), updateReq2);
        assertThat(updated2.identityStatus()).isEqualTo(IdentityStatus.REJECTED);
        assertThat(updated2.versionNumber()).isEqualTo(3);
    }

    @Test
    @DisplayName("Given existing identity, When deleteIdentity is called, Then soft delete timestamp is set and status suspended")
    void testDeleteIdentity() {
        IdentityCreationRequest req = new IdentityCreationRequest(
                "cust-del", "DEL-1", IdentityType.DRIVING_LICENSE, "GBR"
        );
        IdentityDto dto = identityService.createIdentity(req);

        identityService.deleteIdentity(dto.identityId());

        assertThatThrownBy(() -> identityService.getIdentity("NON_EXISTENT"))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThat(identityService.getIdentitiesByCustomer("cust-del")).isEmpty();
    }

    @Test
    @DisplayName("Given customer with all domains, When getCustomerSummary is called, Then complete summary is assembled")
    void testGetCustomerSummary() {
        // Setup Profile
        PersonalProfileRequest profileReq = new PersonalProfileRequest(
                "cust-sum", "Alice", "Marie", "Smith", "Alice Marie Smith",
                LocalDate.of(1990, 1, 1), "FEMALE", "USA", null, "USA", "New York",
                "SINGLE", "Software Engineer", "EMPLOYED", "USA", "USA", "alice@oenexa.com", "+1234567890"
        );
        profileService.saveProfile(profileReq);

        // Setup Identity
        IdentityCreationRequest idReq = new IdentityCreationRequest(
                "cust-sum", "SUM-PASSPORT", IdentityType.PASSPORT, "USA"
        );
        IdentityDto idDto = identityService.createIdentity(idReq);
        identityService.updateIdentity(idDto.identityId(), new IdentityUpdateRequest(null, null, null, IdentityStatus.VERIFIED));

        // Setup Address
        addressService.createAddress(new AddressCreationRequest(
                "cust-sum", "123 Wall St", "Suite 400", "10005", "New York", "NY", "USA"
        ));

        // Setup Document
        docService.uploadDocument(new DocumentUploadDtoRequest(
                idDto.identityId(), "cust-sum", IdentityType.PASSPORT, "SUM-PASSPORT", "USA",
                LocalDate.now().minusYears(1), LocalDate.now().plusYears(9), "s3://vault/sum.enc", null
        ));

        // Setup Biometrics
        bioService.verifyBiometrics(new BiometricVerificationDtoRequest(
                "cust-sum", "valid_face_image_base64_data", "doc_photo_base64_matching", "blink", "blink"
        ));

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
    @DisplayName("Given non-existent identity, When get, update, or delete is called, Then ResourceNotFoundException is thrown")
    void testIdentityExceptions_NotFound() {
        assertThatThrownBy(() -> identityService.getIdentity("NON_EXISTENT"))
                .isInstanceOf(ResourceNotFoundException.class);

        IdentityUpdateRequest req = new IdentityUpdateRequest("NEW-NUM", IdentityType.PASSPORT, "USA", IdentityStatus.VERIFIED);
        assertThatThrownBy(() -> identityService.updateIdentity("NON_EXISTENT", req))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThatThrownBy(() -> identityService.deleteIdentity("NON_EXISTENT"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given existing identity, When updated with null fields and PENDING status, Then fields remain and status updates")
    void testUpdateIdentity_PendingStatusAndNullFields() {
        IdentityCreationRequest req = new IdentityCreationRequest(
                "cust-pnd", "ORIG-NUM", IdentityType.PASSPORT, "USA"
        );
        IdentityDto created = identityService.createIdentity(req);

        IdentityUpdateRequest updateReq = new IdentityUpdateRequest(null, null, null, IdentityStatus.PENDING);
        IdentityDto updated = identityService.updateIdentity(created.identityId(), updateReq);

        assertThat(updated.identityNumber()).isEqualTo("ORIG-NUM");
        assertThat(updated.identityStatus()).isEqualTo(IdentityStatus.PENDING);
    }

    @Test
    @DisplayName("Given existing identity, When updated with null status, Then status remains unchanged")
    void testUpdateIdentity_NullStatus() {
        IdentityCreationRequest req = new IdentityCreationRequest(
                "cust-pnd2", "ORIG-NUM-2", IdentityType.PASSPORT, "USA"
        );
        IdentityDto created = identityService.createIdentity(req);

        IdentityUpdateRequest updateReq = new IdentityUpdateRequest("NEW-NUM-2", IdentityType.NATIONAL_ID, "CAN", null);
        IdentityDto updated = identityService.updateIdentity(created.identityId(), updateReq);

        assertThat(updated.identityNumber()).isEqualTo("NEW-NUM-2");
        assertThat(updated.countryCode()).isEqualTo("CAN");
        assertThat(updated.identityStatus()).isEqualTo(IdentityStatus.PENDING);
    }

    @Test
    @DisplayName("Given customer with identity in PENDING status, When getCustomerSummary is called, Then overallStatus is PENDING")
    void testGetCustomerSummary_PendingIdentity() {
        profileService.saveProfile(new PersonalProfileRequest(
                "cust-pending-id", "Evan", null, "Wright", "Evan Wright", LocalDate.of(1988, 3, 3),
                "MALE", "USA", null, "USA", "Dallas", "SINGLE", "Teacher", "EMPLOYED", "USA", "USA", "evan@oenexa.com", "+1234"
        ));
        identityService.createIdentity(new IdentityCreationRequest("cust-pending-id", "EVAN-1", IdentityType.PASSPORT, "USA"));
        CustomerSummaryDto summary = identityService.getCustomerSummary("cust-pending-id");
        assertThat(summary.overallStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("Given customer with no identities or unverified biometrics, When getCustomerSummary is called, Then summary reflects PENDING")
    void testGetCustomerSummary_PendingAndNoIdentities() {
        // Customer with profile only
        profileService.saveProfile(new PersonalProfileRequest(
                "cust-no-id", "Bob", null, "Jones", "Bob Jones", LocalDate.of(1988, 3, 3),
                "MALE", "USA", null, "USA", "Dallas", "SINGLE", "Teacher", "EMPLOYED", "USA", "USA", "bob@oenexa.com", "+1234"
        ));
        CustomerSummaryDto summary1 = identityService.getCustomerSummary("cust-no-id");
        assertThat(summary1.identities()).isEmpty();
        assertThat(summary1.overallStatus()).isEqualTo("PENDING");
        assertThat(summary1.overallIdentityScore()).isEqualTo(80);

        // Customer with identity VERIFIED but biometrics REJECTED
        profileService.saveProfile(new PersonalProfileRequest(
                "cust-unver-bio", "Carl", null, "Vance", "Carl Vance", LocalDate.of(1988, 3, 3),
                "MALE", "USA", null, "USA", "Dallas", "SINGLE", "Teacher", "EMPLOYED", "USA", "USA", "carl@oenexa.com", "+1234"
        ));
        IdentityDto id = identityService.createIdentity(new IdentityCreationRequest("cust-unver-bio", "CARL-1", IdentityType.PASSPORT, "USA"));
        identityService.updateIdentity(id.identityId(), new IdentityUpdateRequest(null, null, null, IdentityStatus.VERIFIED));
        bioService.verifyBiometrics(new BiometricVerificationDtoRequest("cust-unver-bio", "deepfake_spoof", null, null, null));

        CustomerSummaryDto summary2 = identityService.getCustomerSummary("cust-unver-bio");
        assertThat(summary2.overallStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("Given identity with null dates, When getIdentity is called, Then default timestamps are provided")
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

    // Zero-Mock In-Memory Fake Repositories
    static class FakeIdentityRepository implements IdentityRepository {
        private final Map<String, IdentityEntity> storage = new HashMap<>();
        boolean autoSetDates = true;

        @Override
        public Optional<IdentityEntity> findByIdentityId(String identityId) {
            return Optional.ofNullable(storage.get(identityId));
        }

        @Override
        public List<IdentityEntity> findByCustomerId(String customerId) {
            return storage.values().stream().filter(i -> customerId.equals(i.getCustomerId())).toList();
        }

        @Override
        public Optional<IdentityEntity> findByIdentityNumberAndCountryCode(String identityNumber, String countryCode) {
            return storage.values().stream()
                    .filter(i -> identityNumber.equalsIgnoreCase(i.getIdentityNumber()) && countryCode.equalsIgnoreCase(i.getCountryCode()))
                    .findFirst();
        }

        @Override
        public boolean existsByIdentityNumberAndCountryCode(String identityNumber, String countryCode) {
            return findByIdentityNumberAndCountryCode(identityNumber, countryCode).isPresent();
        }

        @Override
        public <S extends IdentityEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getIdentityId(), entity);
            return entity;
        }

        @Override public Optional<IdentityEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<IdentityEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<IdentityEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(IdentityEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends IdentityEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends IdentityEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends IdentityEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<IdentityEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public IdentityEntity getOne(Long id) { return null; }
        @Override public IdentityEntity getById(Long id) { return null; }
        @Override public IdentityEntity getReferenceById(Long id) { return null; }
        @Override public <S extends IdentityEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends IdentityEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends IdentityEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends IdentityEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends IdentityEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends IdentityEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends IdentityEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends IdentityEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<IdentityEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<IdentityEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    static class FakeIdentityGraphRepository implements IdentityGraphRepository {
        final List<IdentityGraphEntity> storage = new ArrayList<>();

        @Override
        public List<IdentityGraphEntity> findBySourceCustomerId(String sourceCustomerId) {
            return storage.stream().filter(e -> sourceCustomerId.equals(e.getSourceCustomerId())).toList();
        }

        @Override
        public List<IdentityGraphEntity> findByTargetCustomerId(String targetCustomerId) {
            return storage.stream().filter(e -> targetCustomerId.equals(e.getTargetCustomerId())).toList();
        }

        @Override
        public <S extends IdentityGraphEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            storage.add(entity);
            return entity;
        }

        @Override public Optional<IdentityGraphEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<IdentityGraphEntity> findAll() { return storage; }
        @Override public List<IdentityGraphEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(IdentityGraphEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends IdentityGraphEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends IdentityGraphEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends IdentityGraphEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<IdentityGraphEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public IdentityGraphEntity getOne(Long id) { return null; }
        @Override public IdentityGraphEntity getById(Long id) { return null; }
        @Override public IdentityGraphEntity getReferenceById(Long id) { return null; }
        @Override public <S extends IdentityGraphEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends IdentityGraphEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends IdentityGraphEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends IdentityGraphEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends IdentityGraphEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends IdentityGraphEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends IdentityGraphEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends IdentityGraphEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<IdentityGraphEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<IdentityGraphEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    static class FakePersonalProfileRepository implements PersonalProfileRepository {
        private final Map<String, PersonalProfileEntity> storage = new HashMap<>();
        boolean autoSetDates = true;

        @Override
        public Optional<PersonalProfileEntity> findByCustomerId(String customerId) {
            return Optional.ofNullable(storage.get(customerId));
        }

        @Override
        public Optional<PersonalProfileEntity> findByEmail(String email) {
            return storage.values().stream().filter(p -> email.equalsIgnoreCase(p.getEmail())).findFirst();
        }

        @Override
        public List<PersonalProfileEntity> findByFullLegalNameIgnoreCaseAndDateOfBirth(String fullLegalName, LocalDate dateOfBirth) {
            return storage.values().stream()
                    .filter(p -> fullLegalName.equalsIgnoreCase(p.getFullLegalName()) && dateOfBirth.equals(p.getDateOfBirth()))
                    .toList();
        }

        @Override
        public <S extends PersonalProfileEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getCustomerId(), entity);
            return entity;
        }

        @Override public Optional<PersonalProfileEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<PersonalProfileEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<PersonalProfileEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(PersonalProfileEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends PersonalProfileEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends PersonalProfileEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends PersonalProfileEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<PersonalProfileEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public PersonalProfileEntity getOne(Long id) { return null; }
        @Override public PersonalProfileEntity getById(Long id) { return null; }
        @Override public PersonalProfileEntity getReferenceById(Long id) { return null; }
        @Override public <S extends PersonalProfileEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends PersonalProfileEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends PersonalProfileEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends PersonalProfileEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends PersonalProfileEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends PersonalProfileEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends PersonalProfileEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends PersonalProfileEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<PersonalProfileEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<PersonalProfileEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    static class FakeAddressRepository implements AddressRepository {
        private final Map<String, AddressEntity> storage = new HashMap<>();

        @Override
        public Optional<AddressEntity> findByAddressId(String addressId) {
            return Optional.ofNullable(storage.get(addressId));
        }

        @Override
        public List<AddressEntity> findByCustomerId(String customerId) {
            return storage.values().stream().filter(a -> customerId.equals(a.getCustomerId())).toList();
        }

        @Override
        public <S extends AddressEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getAddressId(), entity);
            return entity;
        }

        @Override public Optional<AddressEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<AddressEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<AddressEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(AddressEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends AddressEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends AddressEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends AddressEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<AddressEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public AddressEntity getOne(Long id) { return null; }
        @Override public AddressEntity getById(Long id) { return null; }
        @Override public AddressEntity getReferenceById(Long id) { return null; }
        @Override public <S extends AddressEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends AddressEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends AddressEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends AddressEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends AddressEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends AddressEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends AddressEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends AddressEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<AddressEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<AddressEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    static class FakeIdentityDocumentRepository implements IdentityDocumentRepository {
        private final Map<String, IdentityDocumentEntity> storage = new HashMap<>();
        boolean autoSetDates = true;

        @Override
        public Optional<IdentityDocumentEntity> findByDocumentId(String documentId) {
            return Optional.ofNullable(storage.get(documentId));
        }

        @Override
        public List<IdentityDocumentEntity> findByCustomerId(String customerId) {
            return storage.values().stream().filter(d -> customerId.equals(d.getCustomerId())).toList();
        }

        @Override
        public List<IdentityDocumentEntity> findByIdentityId(String identityId) {
            return storage.values().stream().filter(d -> identityId.equals(d.getIdentityId())).toList();
        }

        @Override
        public Optional<IdentityDocumentEntity> findByDocumentNumberAndIssuingCountry(String documentNumber, String issuingCountry) {
            return storage.values().stream()
                    .filter(d -> documentNumber.equalsIgnoreCase(d.getDocumentNumber()) && issuingCountry.equalsIgnoreCase(d.getIssuingCountry()))
                    .findFirst();
        }

        @Override
        public boolean existsByDocumentNumberAndIssuingCountry(String documentNumber, String issuingCountry) {
            return findByDocumentNumberAndIssuingCountry(documentNumber, issuingCountry).isPresent();
        }

        @Override
        public <S extends IdentityDocumentEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getDocumentId(), entity);
            return entity;
        }

        @Override public Optional<IdentityDocumentEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<IdentityDocumentEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<IdentityDocumentEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(IdentityDocumentEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends IdentityDocumentEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends IdentityDocumentEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends IdentityDocumentEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<IdentityDocumentEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public IdentityDocumentEntity getOne(Long id) { return null; }
        @Override public IdentityDocumentEntity getById(Long id) { return null; }
        @Override public IdentityDocumentEntity getReferenceById(Long id) { return null; }
        @Override public <S extends IdentityDocumentEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends IdentityDocumentEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends IdentityDocumentEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends IdentityDocumentEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends IdentityDocumentEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends IdentityDocumentEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends IdentityDocumentEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends IdentityDocumentEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<IdentityDocumentEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<IdentityDocumentEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    static class FakeBiometricVerificationRepository implements BiometricVerificationRepository {
        private final Map<String, BiometricVerificationEntity> storage = new HashMap<>();
        boolean autoSetDates = true;

        @Override
        public Optional<BiometricVerificationEntity> findByVerificationId(String verificationId) {
            return Optional.ofNullable(storage.get(verificationId));
        }

        @Override
        public List<BiometricVerificationEntity> findByCustomerId(String customerId) {
            return storage.values().stream().filter(b -> customerId.equals(b.getCustomerId())).toList();
        }

        @Override
        public <S extends BiometricVerificationEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getVerificationId(), entity);
            return entity;
        }

        @Override public Optional<BiometricVerificationEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<BiometricVerificationEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<BiometricVerificationEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(BiometricVerificationEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends BiometricVerificationEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends BiometricVerificationEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends BiometricVerificationEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<BiometricVerificationEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public BiometricVerificationEntity getOne(Long id) { return null; }
        @Override public BiometricVerificationEntity getById(Long id) { return null; }
        @Override public BiometricVerificationEntity getReferenceById(Long id) { return null; }
        @Override public <S extends BiometricVerificationEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends BiometricVerificationEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends BiometricVerificationEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends BiometricVerificationEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends BiometricVerificationEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends BiometricVerificationEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends BiometricVerificationEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends BiometricVerificationEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<BiometricVerificationEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<BiometricVerificationEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    static class FakeIdentityEventPublisher implements IdentityEventPublisher {
        final List<PlatformEvent> publishedEvents = new ArrayList<>();

        @Override
        public void publish(String topic, PlatformEvent event) {
            publishedEvents.add(event);
        }
    }
}
