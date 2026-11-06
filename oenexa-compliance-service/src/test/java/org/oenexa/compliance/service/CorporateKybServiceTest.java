package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.*;
import org.oenexa.compliance.entity.*;
import org.oenexa.compliance.kafka.KybEventPublisher;
import org.oenexa.compliance.repository.*;
import org.oenexa.compliance.service.impl.CorporateKybServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CorporateKybServiceTest {

    private FakeCorporateKybRepository fakeKybRepo;
    private FakeCorporateShareholderRepository fakeShareholderRepo;
    private FakeCorporateOfficerRepository fakeOfficerRepo;
    private FakeCorporateDocumentRepository fakeDocumentRepo;
    private FakeKybEventPublisher fakeEventPublisher;
    private CorporateKybService kybService;

    @BeforeEach
    void setUp() {
        fakeKybRepo = new FakeCorporateKybRepository();
        fakeShareholderRepo = new FakeCorporateShareholderRepository();
        fakeOfficerRepo = new FakeCorporateOfficerRepository();
        fakeDocumentRepo = new FakeCorporateDocumentRepository();
        fakeEventPublisher = new FakeKybEventPublisher();

        kybService = new CorporateKybServiceImpl(
                fakeKybRepo,
                fakeShareholderRepo,
                fakeOfficerRepo,
                fakeDocumentRepo,
                new UboTraversalEngine(),
                new CorporateRiskEngine(),
                fakeEventPublisher
        );
    }

    @Test
    @DisplayName("Given verified registration, UBOs, and directors, When verifyBusiness is called, Then APPROVED decision is returned")
    void testVerifyBusiness_Approved() {
        CorporateKybRequest request = new CorporateKybRequest(
                "biz-1", "REG-123456", "Oenexa Global Holdings Inc.", "USA",
                "[{\"name\":\"John Doe\",\"share\":51.0}]", true
        );

        CorporateKybDto dto = kybService.verifyBusiness(request);

        assertThat(dto.decision()).isEqualTo(ComplianceDecision.APPROVED);
        assertThat(dto.corporateRiskRating()).isEqualTo("LOW");
        assertThat(dto.registrationVerified()).isTrue();
        assertThat(dto.uboIdentified()).isTrue();
        assertThat(dto.directorsVerified()).isTrue();
        assertThat(dto.auditSignature()).isNotNull();
    }

    @Test
    @DisplayName("Given missing UBO or unverified directors, When verifyBusiness is called, Then PENDING_REVIEW decision is returned")
    void testVerifyBusiness_PendingReview() {
        CorporateKybRequest request = new CorporateKybRequest(
                "biz-2", "REG-99999", "Unknown Offshore LLC", "BVI",
                null, false
        );

        CorporateKybDto dto = kybService.verifyBusiness(request);

        assertThat(dto.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);
        assertThat(dto.corporateRiskRating()).isEqualTo("MEDIUM");
        assertThat(dto.uboIdentified()).isFalse();
    }

    @Test
    @DisplayName("Given short or null registration number and blank UBO, When verifyBusiness is called, Then flags are false")
    void testVerifyBusiness_ShortRegAndBlankUbo() {
        CorporateKybRequest request1 = new CorporateKybRequest(
                "biz-short", "123", "Short Reg LLC", "USA", "   ", true
        );
        CorporateKybDto dto1 = kybService.verifyBusiness(request1);
        assertThat(dto1.registrationVerified()).isFalse();
        assertThat(dto1.uboIdentified()).isFalse();

        CorporateKybRequest request2 = new CorporateKybRequest(
                "biz-null", null, "Null Reg LLC", "USA", "", true
        );
        CorporateKybDto dto2 = kybService.verifyBusiness(request2);
        assertThat(dto2.registrationVerified()).isFalse();
        assertThat(dto2.uboIdentified()).isFalse();
    }

    @Test
    @DisplayName("Given verified registration and UBO but unverified directors, When verifyBusiness is called, Then decision is PENDING_REVIEW")
    void testVerifyBusiness_DirectorsNotVerified() {
        CorporateKybRequest request = new CorporateKybRequest(
                "biz-directors-unverified", "REG-12345", "Valid Reg and UBO Corp", "USA",
                "[{\"name\":\"Alice\",\"share\":60.0}]", false
        );
        CorporateKybDto dto = kybService.verifyBusiness(request);
        assertThat(dto.registrationVerified()).isTrue();
        assertThat(dto.uboIdentified()).isTrue();
        assertThat(dto.directorsVerified()).isFalse();
        assertThat(dto.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);
    }

    @Test
    @DisplayName("Given existing business in repository, When verifyBusiness is called again, Then existing entity is updated")
    void testVerifyBusiness_UpdateExisting() {
        CorporateKybEntity existing = new CorporateKybEntity();
        existing.setBusinessId("biz-update");
        existing.setLegalName("Old Name Corp");
        existing.setCompanyRegistrationNumber("REG-OLD");
        existing.setJurisdiction("USA");
        fakeKybRepo.save(existing);

        CorporateKybRequest updateRequest = new CorporateKybRequest(
                "biz-update", "REG-NEW-12345", "New Name Corp", "USA", "UBO", true
        );
        CorporateKybDto updated = kybService.verifyBusiness(updateRequest);

        assertThat(updated.legalName()).isEqualTo("New Name Corp");
        assertThat(updated.companyRegistrationNumber()).isEqualTo("REG-NEW-12345");
    }

    @Test
    @DisplayName("Given existing business, When getBusinessKyb is called, Then DTO is returned")
    void testGetBusinessKyb_Found() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setBusinessId("biz-found");
        entity.setLegalName("Found Corp");
        entity.setCompanyRegistrationNumber("REG-8888");
        entity.setJurisdiction("GBR");
        entity.setDecision(ComplianceDecision.APPROVED);
        fakeKybRepo.save(entity);

        CorporateKybDto dto = kybService.getBusinessKyb("biz-found");

        assertThat(dto.legalName()).isEqualTo("Found Corp");
    }

    @Test
    @DisplayName("Given non-existing business, When getBusinessKyb is called, Then ResourceNotFoundException is thrown")
    void testGetBusinessKyb_NotFound() {
        assertThatThrownBy(() -> kybService.getBusinessKyb("biz-nonexistent"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given full onboarding request, When onboardBusiness is called, Then entity is created and evaluated")
    void testOnboardBusiness() {
        CorporateKybRequest request = new CorporateKybRequest(
                "biz-onboard-1", "REG-87654321", "Titan Technologies Ltd", "USA",
                "Delaware Division of Corporations", "TAX-US-99", "100 Market St",
                "LLC", "TECHNOLOGY", "{}", true
        );

        CorporateKybDto dto = kybService.onboardBusiness(request);

        assertThat(dto.businessId()).isEqualTo("biz-onboard-1");
        assertThat(dto.legalName()).isEqualTo("Titan Technologies Ltd");
        assertThat(dto.tradeRegistryName()).isEqualTo("Delaware Division of Corporations");
        assertThat(dto.businessType()).isEqualTo("LLC");
    }

    @Test
    @DisplayName("Given corporate tree with shareholders, When traverseCorporateTree is called, Then summary with UBOs is returned")
    void testTraverseCorporateTree() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setBusinessId("biz-tree-1");
        entity.setLegalName("Tree Corp");
        entity.setCompanyRegistrationNumber("REG-11111");
        entity.setJurisdiction("USA");
        fakeKybRepo.save(entity);

        CorporateShareholderDto sh = new CorporateShareholderDto(
                "SH-1", "biz-tree-1", "ind-1", "Frank Owner", "INDIVIDUAL",
                new BigDecimal("60.00"), "USA", false, false
        );
        kybService.addShareholder(sh);

        CorporateOfficerDto officer = new CorporateOfficerDto(
                "OFF-1", "biz-tree-1", "Frank Owner", "DIRECTOR", "1980-01-01",
                "USA", "USA", false, false, false
        );
        kybService.addOfficer(officer);

        CorporateTreeSummaryDto summary = kybService.traverseCorporateTree("biz-tree-1");

        assertThat(summary.businessId()).isEqualTo("biz-tree-1");
        assertThat(summary.identifiedUbos()).hasSize(1);
        assertThat(summary.identifiedUbos().get(0).name()).isEqualTo("Frank Owner");
        assertThat(summary.officers()).hasSize(1);
        assertThat(fakeEventPublisher.uboEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given officers, shareholders, and documents management, When added and retrieved, Then repository state matches")
    void testSubEntityManagement() {
        CorporateOfficerDto off = new CorporateOfficerDto(
                "OFF-10", "biz-sub", "Alice Director", "DIRECTOR", "1985-05-05",
                "GBR", "GBR", "PASSPORT", "P123456", false, false, false, "VERIFIED", LocalDateTime.now()
        );
        CorporateOfficerDto addedOff = kybService.addOfficer(off);
        assertThat(addedOff.name()).isEqualTo("Alice Director");
        assertThat(kybService.getOfficers("biz-sub")).hasSize(1);

        CorporateShareholderDto sh = new CorporateShareholderDto(
                "SH-10", "biz-sub", "ind-10", "Alice Director", "INDIVIDUAL",
                new BigDecimal("40.00"), new BigDecimal("40.00"), "ORDINARY", false, "GBR", false, false
        );
        CorporateShareholderDto addedSh = kybService.addShareholder(sh);
        assertThat(addedSh.ownerName()).isEqualTo("Alice Director");
        assertThat(kybService.getShareholders("biz-sub")).hasSize(1);

        CorporateDocumentDto doc = new CorporateDocumentDto(
                "DOC-10", "biz-sub", "CERTIFICATE_OF_INCORPORATION", "REF-999",
                "cert.pdf", "Companies House", "GBR", "2020-01-01", null, "VERIFIED", null
        );
        CorporateDocumentDto addedDoc = kybService.addDocument(doc);
        assertThat(addedDoc.documentType()).isEqualTo("CERTIFICATE_OF_INCORPORATION");
        assertThat(kybService.getDocuments("biz-sub")).hasSize(1);
    }

    @Test
    @DisplayName("Given clean profile with verified docs and UBOs, When evaluateBusinessDecision is called, Then APPROVED is returned and event published")
    void testEvaluateBusinessDecision_Approved() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setBusinessId("biz-appr");
        entity.setLegalName("Approved Global Inc");
        entity.setCompanyRegistrationNumber("REG-888888");
        entity.setJurisdiction("USA");
        fakeKybRepo.save(entity);

        kybService.addShareholder(new CorporateShareholderDto(
                "SH-APP", "biz-appr", "ind-app", "Grace Owner", "INDIVIDUAL",
                new BigDecimal("100.00"), "USA", false, false
        ));
        kybService.addOfficer(new CorporateOfficerDto(
                "OFF-APP", "biz-appr", "Grace Owner", "DIRECTOR", "1980-01-01",
                "USA", "USA", false, false, false
        ));
        kybService.addDocument(new CorporateDocumentDto(
                "DOC-APP", "biz-appr", "CERTIFICATE_OF_INCORPORATION", "REF-APP", "Delaware", "USA"
        ));

        CorporateKybDto result = kybService.evaluateBusinessDecision("biz-appr");

        assertThat(result.decision()).isEqualTo(ComplianceDecision.APPROVED);
        assertThat(result.corporateRiskRating()).isEqualTo("LOW");
        assertThat(result.riskScore()).isEqualTo(100);
        assertThat(fakeEventPublisher.verifiedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given sanctioned jurisdiction company, When evaluateBusinessDecision is called, Then REJECTED is returned and event published")
    void testEvaluateBusinessDecision_Rejected() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setBusinessId("biz-sanc");
        entity.setLegalName("Sanctioned Entity");
        entity.setCompanyRegistrationNumber("REG-00000");
        entity.setJurisdiction("KP");
        fakeKybRepo.save(entity);

        CorporateKybDto result = kybService.evaluateBusinessDecision("biz-sanc");

        assertThat(result.decision()).isEqualTo(ComplianceDecision.REJECTED);
        assertThat(result.corporateRiskRating()).isEqualTo("CRITICAL");
        assertThat(result.riskScore()).isEqualTo(950);
        assertThat(fakeEventPublisher.rejectedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given non-existent business, When evaluateBusinessDecision or traverse is called, Then ResourceNotFoundException is thrown")
    void testEvaluateBusinessDecision_NotFound() {
        assertThatThrownBy(() -> kybService.evaluateBusinessDecision("UNKNOWN"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> kybService.traverseCorporateTree("UNKNOWN"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given null and default fields in sub-entities, When added, Then default values and UUIDs are assigned")
    void testAddSubEntitiesWithNullDefaults() {
        // Officer with null ID and null verificationStatus
        CorporateOfficerDto offNull = new CorporateOfficerDto(
                null, "biz-defaults", "Default Officer", "DIRECTOR", null,
                null, null, null, null, false, false, false, null, null
        );
        CorporateOfficerDto savedOff = kybService.addOfficer(offNull);
        assertThat(savedOff.officerId()).startsWith("OFF-");
        assertThat(savedOff.verificationStatus()).isEqualTo("VERIFIED");

        // Shareholder with null ID, null voting rights, null share class
        CorporateShareholderDto shNull = new CorporateShareholderDto(
                null, "biz-defaults", "ind-def", "Default Holder", "INDIVIDUAL",
                new BigDecimal("20.00"), null, null, false, "USA", false, false
        );
        CorporateShareholderDto savedSh = kybService.addShareholder(shNull);
        assertThat(savedSh.shareholderId()).startsWith("SH-");
        assertThat(savedSh.votingRightsPercentage()).isEqualTo(new BigDecimal("20.00"));
        assertThat(savedSh.shareClass()).isEqualTo("ORDINARY");

        // Document with null ID, null fileName, null verificationStatus
        CorporateDocumentDto docNull = new CorporateDocumentDto(
                null, "biz-defaults", "ARTICLES_OF_ASSOCIATION", "REF-NULL",
                null, "Authority", "USA", "2021-01-01", null, null, null
        );
        CorporateDocumentDto savedDoc = kybService.addDocument(docNull);
        assertThat(savedDoc.documentId()).startsWith("DOC-");
        assertThat(savedDoc.fileName()).isEqualTo("ARTICLES_OF_ASSOCIATION.pdf");
        assertThat(savedDoc.verificationStatus()).isEqualTo("VERIFIED");
    }

    @Test
    @DisplayName("Given existing business or null/short reg number, When onboardBusiness is called, Then handled properly")
    void testOnboardBusiness_EdgeCases() {
        // Pre-existing business in repo (executes findByBusinessId hit, skipping orElseGet)
        CorporateKybEntity existing = new CorporateKybEntity();
        existing.setBusinessId("biz-exist-onboard");
        fakeKybRepo.save(existing);

        CorporateKybRequest reqExisting = new CorporateKybRequest(
                "biz-exist-onboard", "REG-55555", "Existing Onboard Corp", "USA", "{}", true
        );
        CorporateKybDto dtoExisting = kybService.onboardBusiness(reqExisting);
        assertThat(dtoExisting.legalName()).isEqualTo("Existing Onboard Corp");

        // Business with null registration number
        CorporateKybRequest reqNullReg = new CorporateKybRequest(
                "biz-null-reg", null, "Null Reg Corp", "USA", "{}", true
        );
        CorporateKybDto dtoNullReg = kybService.onboardBusiness(reqNullReg);
        assertThat(dtoNullReg.registrationVerified()).isFalse();

        // Business with short registration number
        CorporateKybRequest reqShortReg = new CorporateKybRequest(
                "biz-short-reg", "12", "Short Reg Corp", "USA", "{}", true
        );
        CorporateKybDto dtoShortReg = kybService.onboardBusiness(reqShortReg);
        assertThat(dtoShortReg.registrationVerified()).isFalse();
    }

    @Test
    @DisplayName("Given corporate tree with no UBOs, When traverseCorporateTree is called, Then no UBO event is published")
    void testTraverseCorporateTree_NoUbos() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setBusinessId("biz-no-ubo");
        entity.setLegalName("No UBO Corp");
        entity.setCompanyRegistrationNumber("REG-99999");
        entity.setJurisdiction("USA");
        fakeKybRepo.save(entity);

        int initialUboEvents = fakeEventPublisher.uboEvents.size();
        CorporateTreeSummaryDto summary = kybService.traverseCorporateTree("biz-no-ubo");

        assertThat(summary.identifiedUbos()).isEmpty();
        assertThat(fakeEventPublisher.uboEvents.size()).isEqualTo(initialUboEvents);
    }

    @Test
    @DisplayName("Given incomplete business, When evaluateBusinessDecision is called, Then decision is PENDING_REVIEW and no verified/rejected event is published")
    void testEvaluateBusinessDecision_PendingReview() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setBusinessId("biz-pending");
        entity.setLegalName("Pending Review Corp");
        entity.setCompanyRegistrationNumber("REG-12345");
        entity.setJurisdiction("USA");
        fakeKybRepo.save(entity);

        int verifiedCount = fakeEventPublisher.verifiedEvents.size();
        int rejectedCount = fakeEventPublisher.rejectedEvents.size();

        CorporateKybDto result = kybService.evaluateBusinessDecision("biz-pending");

        assertThat(result.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);
        assertThat(fakeEventPublisher.verifiedEvents.size()).isEqualTo(verifiedCount);
        assertThat(fakeEventPublisher.rejectedEvents.size()).isEqualTo(rejectedCount);
    }

    @Test
    @DisplayName("Given computeHmacSignature with various algorithms, When called, Then valid hex or fallback is returned")
    void testComputeHmacSignatureAlgorithms() {
        CorporateKybServiceImpl impl = (CorporateKybServiceImpl) kybService;

        String hmacSha256 = impl.computeHmacSignature("test-payload", "HmacSHA256");
        assertThat(hmacSha256).isNotNull().isNotEmpty();

        // null algorithm fallback
        String defaultHmac = impl.computeHmacSignature("test-payload", null);
        assertThat(defaultHmac).isEqualTo(hmacSha256);

        // blank algorithm fallback
        String blankHmac = impl.computeHmacSignature("test-payload", "   ");
        assertThat(blankHmac).isEqualTo(hmacSha256);

        // invalid algorithm exception fallback
        String fallbackHmac = impl.computeHmacSignature("test-payload", "INVALID_ALGORITHM_XYZ");
        assertThat(fallbackHmac).startsWith("SIG-FALLBACK-");
    }

    // Zero-Mock In-Memory Fake Repositories
    public static class FakeCorporateKybRepository implements CorporateKybRepository {
        private final Map<String, CorporateKybEntity> storage = new HashMap<>();

        @Override public Optional<CorporateKybEntity> findByBusinessId(String businessId) { return Optional.ofNullable(storage.get(businessId)); }
        @Override public Optional<CorporateKybEntity> findByCompanyRegistrationNumber(String regNo) { return storage.values().stream().filter(e -> regNo.equals(e.getCompanyRegistrationNumber())).findFirst(); }
        @Override public List<CorporateKybEntity> findByJurisdiction(String jurisdiction) { return storage.values().stream().filter(e -> jurisdiction.equals(e.getJurisdiction())).toList(); }

        @Override
        public <S extends CorporateKybEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getBusinessId(), entity);
            return entity;
        }

        @Override public Optional<CorporateKybEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CorporateKybEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<CorporateKybEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CorporateKybEntity entity) { storage.remove(entity.getBusinessId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CorporateKybEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends CorporateKybEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CorporateKybEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CorporateKybEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CorporateKybEntity getOne(Long id) { return null; }
        @Override public CorporateKybEntity getById(Long id) { return null; }
        @Override public CorporateKybEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CorporateKybEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends CorporateKybEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends CorporateKybEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends CorporateKybEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends CorporateKybEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends CorporateKybEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends CorporateKybEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CorporateKybEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CorporateKybEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<CorporateKybEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    static class FakeCorporateShareholderRepository implements CorporateShareholderRepository {
        private final Map<String, CorporateShareholderEntity> storage = new HashMap<>();

        @Override public Optional<CorporateShareholderEntity> findByShareholderId(String id) { return Optional.ofNullable(storage.get(id)); }
        @Override public List<CorporateShareholderEntity> findByBusinessId(String businessId) { return storage.values().stream().filter(s -> businessId.equals(s.getBusinessId())).toList(); }
        @Override public List<CorporateShareholderEntity> findByOwnerEntityId(String ownerId) { return storage.values().stream().filter(s -> ownerId.equals(s.getOwnerEntityId())).toList(); }

        @Override
        public <S extends CorporateShareholderEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getShareholderId(), entity);
            return entity;
        }

        @Override public Optional<CorporateShareholderEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CorporateShareholderEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<CorporateShareholderEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CorporateShareholderEntity entity) { storage.remove(entity.getShareholderId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CorporateShareholderEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends CorporateShareholderEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CorporateShareholderEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CorporateShareholderEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CorporateShareholderEntity getOne(Long id) { return null; }
        @Override public CorporateShareholderEntity getById(Long id) { return null; }
        @Override public CorporateShareholderEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CorporateShareholderEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends CorporateShareholderEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends CorporateShareholderEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends CorporateShareholderEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends CorporateShareholderEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends CorporateShareholderEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends CorporateShareholderEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CorporateShareholderEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CorporateShareholderEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<CorporateShareholderEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    static class FakeCorporateOfficerRepository implements CorporateOfficerRepository {
        private final Map<String, CorporateOfficerEntity> storage = new HashMap<>();

        @Override public Optional<CorporateOfficerEntity> findByOfficerId(String id) { return Optional.ofNullable(storage.get(id)); }
        @Override public List<CorporateOfficerEntity> findByBusinessId(String businessId) { return storage.values().stream().filter(o -> businessId.equals(o.getBusinessId())).toList(); }

        @Override
        public <S extends CorporateOfficerEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getOfficerId(), entity);
            return entity;
        }

        @Override public Optional<CorporateOfficerEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CorporateOfficerEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<CorporateOfficerEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CorporateOfficerEntity entity) { storage.remove(entity.getOfficerId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CorporateOfficerEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends CorporateOfficerEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CorporateOfficerEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CorporateOfficerEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CorporateOfficerEntity getOne(Long id) { return null; }
        @Override public CorporateOfficerEntity getById(Long id) { return null; }
        @Override public CorporateOfficerEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CorporateOfficerEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends CorporateOfficerEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends CorporateOfficerEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends CorporateOfficerEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends CorporateOfficerEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends CorporateOfficerEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends CorporateOfficerEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CorporateOfficerEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CorporateOfficerEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<CorporateOfficerEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    static class FakeCorporateDocumentRepository implements CorporateDocumentRepository {
        private final Map<String, CorporateDocumentEntity> storage = new HashMap<>();

        @Override public Optional<CorporateDocumentEntity> findByDocumentId(String id) { return Optional.ofNullable(storage.get(id)); }
        @Override public List<CorporateDocumentEntity> findByBusinessId(String businessId) { return storage.values().stream().filter(d -> businessId.equals(d.getBusinessId())).toList(); }

        @Override
        public <S extends CorporateDocumentEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getDocumentId(), entity);
            return entity;
        }

        @Override public Optional<CorporateDocumentEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CorporateDocumentEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<CorporateDocumentEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CorporateDocumentEntity entity) { storage.remove(entity.getDocumentId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CorporateDocumentEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends CorporateDocumentEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CorporateDocumentEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CorporateDocumentEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CorporateDocumentEntity getOne(Long id) { return null; }
        @Override public CorporateDocumentEntity getById(Long id) { return null; }
        @Override public CorporateDocumentEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CorporateDocumentEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends CorporateDocumentEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends CorporateDocumentEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends CorporateDocumentEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends CorporateDocumentEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends CorporateDocumentEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends CorporateDocumentEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CorporateDocumentEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CorporateDocumentEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<CorporateDocumentEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    static class FakeKybEventPublisher implements KybEventPublisher {
        public final List<PlatformEvent> verifiedEvents = new ArrayList<>();
        public final List<PlatformEvent> rejectedEvents = new ArrayList<>();
        public final List<PlatformEvent> uboEvents = new ArrayList<>();

        @Override public void publishKybVerified(PlatformEvent event) { verifiedEvents.add(event); }
        @Override public void publishKybRejected(PlatformEvent event) { rejectedEvents.add(event); }
        @Override public void publishUboIdentified(PlatformEvent event) { uboEvents.add(event); }
    }
}
