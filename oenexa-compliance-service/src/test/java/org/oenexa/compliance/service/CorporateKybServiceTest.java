package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.CorporateDocumentDto;
import org.oenexa.compliance.dto.CorporateKybDto;
import org.oenexa.compliance.dto.CorporateKybRequest;
import org.oenexa.compliance.dto.CorporateOfficerDto;
import org.oenexa.compliance.dto.CorporateShareholderDto;
import org.oenexa.compliance.dto.CorporateTreeSummaryDto;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;
import org.oenexa.compliance.service.fake.FakeKybRepositories.FakeCorporateDocumentRepository;
import org.oenexa.compliance.service.fake.FakeKybRepositories.FakeCorporateKybRepository;
import org.oenexa.compliance.service.fake.FakeKybRepositories.FakeCorporateOfficerRepository;
import org.oenexa.compliance.service.fake.FakeKybRepositories.FakeCorporateShareholderRepository;
import org.oenexa.compliance.service.fake.FakeKybRepositories.FakeKybEventPublisher;
import org.oenexa.compliance.service.impl.CorporateKybServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
        ComplianceTestSecretHelper.ensureTestSecret();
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
}
