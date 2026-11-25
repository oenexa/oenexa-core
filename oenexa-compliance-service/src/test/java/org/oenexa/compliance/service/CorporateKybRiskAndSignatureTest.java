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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CorporateKybRiskAndSignatureTest {

    private FakeCorporateKybRepository fakeKybRepo;
    private FakeCorporateShareholderRepository fakeShareholderRepo;
    private FakeCorporateOfficerRepository fakeOfficerRepo;
    private FakeCorporateDocumentRepository fakeDocumentRepo;
    private FakeKybEventPublisher fakeEventPublisher;
    private CorporateKybServiceImpl kybService;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        fakeKybRepo = new FakeCorporateKybRepository();
        fakeShareholderRepo = new FakeCorporateShareholderRepository();
        fakeOfficerRepo = new FakeCorporateOfficerRepository();
        fakeDocumentRepo = new FakeCorporateDocumentRepository();
        fakeEventPublisher = new FakeKybEventPublisher();
        kybService = new CorporateKybServiceImpl(
                fakeKybRepo, fakeShareholderRepo, fakeOfficerRepo, fakeDocumentRepo,
                new UboTraversalEngine(), new CorporateRiskEngine(), fakeEventPublisher
        );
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
        CorporateOfficerDto offNull = new CorporateOfficerDto(
                null, "biz-defaults", "Default Officer", "DIRECTOR", null,
                null, null, null, null, false, false, false, null, null
        );
        CorporateOfficerDto savedOff = kybService.addOfficer(offNull);
        assertThat(savedOff.officerId()).startsWith("OFF-");
        assertThat(savedOff.verificationStatus()).isEqualTo("VERIFIED");

        CorporateShareholderDto shNull = new CorporateShareholderDto(
                null, "biz-defaults", "ind-def", "Default Holder", "INDIVIDUAL",
                new BigDecimal("20.00"), null, null, false, "USA", false, false
        );
        CorporateShareholderDto savedSh = kybService.addShareholder(shNull);
        assertThat(savedSh.shareholderId()).startsWith("SH-");
        assertThat(savedSh.votingRightsPercentage()).isEqualTo(new BigDecimal("20.00"));
        assertThat(savedSh.shareClass()).isEqualTo("ORDINARY");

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
        CorporateKybEntity existing = new CorporateKybEntity();
        existing.setBusinessId("biz-exist-onboard");
        fakeKybRepo.save(existing);

        CorporateKybRequest reqExisting = new CorporateKybRequest(
                "biz-exist-onboard", "REG-55555", "Existing Onboard Corp", "USA", "{}", true
        );
        CorporateKybDto dtoExisting = kybService.onboardBusiness(reqExisting);
        assertThat(dtoExisting.legalName()).isEqualTo("Existing Onboard Corp");

        CorporateKybRequest reqNullReg = new CorporateKybRequest(
                "biz-null-reg", null, "Null Reg Corp", "USA", "{}", true
        );
        CorporateKybDto dtoNullReg = kybService.onboardBusiness(reqNullReg);
        assertThat(dtoNullReg.registrationVerified()).isFalse();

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
    @DisplayName("Given computeHmacSignature with various algorithms, When called, Then fails closed on invalid algorithm")
    void testComputeHmacSignatureAlgorithms() {
        String hmacSha256 = kybService.computeHmacSignature("test-payload", "HmacSHA256");
        assertThat(hmacSha256).isNotNull().isNotEmpty();

        String defaultHmac = kybService.computeHmacSignature("test-payload", null);
        assertThat(defaultHmac).isEqualTo(hmacSha256);

        String blankHmac = kybService.computeHmacSignature("test-payload", "   ");
        assertThat(blankHmac).isEqualTo(hmacSha256);

        assertThatThrownBy(() -> kybService.computeHmacSignature("test-payload", "INVALID_ALGORITHM_XYZ"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Compliance HMAC signing failed");
    }
}
