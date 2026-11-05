package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.compliance.dto.CorporateShareholderDto;
import org.oenexa.compliance.dto.UboResolutionDto;
import org.oenexa.compliance.entity.CorporateDocumentEntity;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.entity.CorporateOfficerEntity;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CorporateRiskEngineTest {

    private CorporateRiskEngine engine;

    @BeforeEach
    void setUp() {
        engine = new CorporateRiskEngine();
    }

    @Test
    @DisplayName("Given sanctioned jurisdiction (RU, IR, KP), When evaluated, Then CRITICAL REJECTED is returned")
    void testSanctionedJurisdiction() {
        for (String j : List.of("RU", "IR", "KP", "SY", "CU")) {
            CorporateKybEntity entity = new CorporateKybEntity();
            entity.setJurisdiction(j);
            entity.setCompanyRegistrationNumber("REG-12345");

            UboTraversalEngine.TraversalResult tr = new UboTraversalEngine.TraversalResult(List.of(), 1, false, List.of());
            CorporateRiskEngine.RiskEvaluation result = engine.evaluate(entity, List.of(), List.of(), List.of(), tr);

            assertThat(result.decision()).isEqualTo(ComplianceDecision.REJECTED);
            assertThat(result.riskRating()).isEqualTo("CRITICAL");
            assertThat(result.riskScore()).isEqualTo(950);
        }
    }

    @Test
    @DisplayName("Given sanctioned officer, When evaluated, Then CRITICAL REJECTED is returned")
    void testSanctionedOfficer() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setJurisdiction("USA");
        entity.setCompanyRegistrationNumber("REG-12345");

        CorporateOfficerEntity officer = new CorporateOfficerEntity();
        officer.setName("Bad Actor");
        officer.setSanctionListed(true);

        UboTraversalEngine.TraversalResult tr = new UboTraversalEngine.TraversalResult(List.of(), 1, false, List.of());
        CorporateRiskEngine.RiskEvaluation result = engine.evaluate(entity, List.of(), List.of(officer), List.of(), tr);

        assertThat(result.decision()).isEqualTo(ComplianceDecision.REJECTED);
        assertThat(result.riskRating()).isEqualTo("CRITICAL");
        assertThat(result.riskScore()).isEqualTo(1000);
    }

    @Test
    @DisplayName("Given disqualified officer, When evaluated, Then CRITICAL REJECTED is returned")
    void testDisqualifiedOfficer() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setJurisdiction("GBR");
        entity.setCompanyRegistrationNumber("REG-12345");

        CorporateOfficerEntity officer = new CorporateOfficerEntity();
        officer.setName("Disqualified Director");
        officer.setDisqualified(true);

        UboTraversalEngine.TraversalResult tr = new UboTraversalEngine.TraversalResult(List.of(), 1, false, List.of());
        CorporateRiskEngine.RiskEvaluation result = engine.evaluate(entity, List.of(), List.of(officer), List.of(), tr);

        assertThat(result.decision()).isEqualTo(ComplianceDecision.REJECTED);
        assertThat(result.riskRating()).isEqualTo("CRITICAL");
        assertThat(result.riskScore()).isEqualTo(900);
    }

    @Test
    @DisplayName("Given sanctioned UBO, When evaluated, Then CRITICAL REJECTED is returned")
    void testSanctionedUbo() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setJurisdiction("USA");
        entity.setCompanyRegistrationNumber("REG-12345");

        UboResolutionDto ubo = new UboResolutionDto(
                "ind-1", "Sanctioned Person", "RUS", new BigDecimal("50.00"), true, 1, "VOTING_EQUITY", false, true, List.of()
        );

        UboTraversalEngine.TraversalResult tr = new UboTraversalEngine.TraversalResult(List.of(ubo), 1, false, List.of());
        CorporateRiskEngine.RiskEvaluation result = engine.evaluate(entity, List.of(ubo), List.of(), List.of(), tr);

        assertThat(result.decision()).isEqualTo(ComplianceDecision.REJECTED);
        assertThat(result.riskRating()).isEqualTo("CRITICAL");
        assertThat(result.riskScore()).isEqualTo(1000);
    }

    @Test
    @DisplayName("Given PEP exposure in UBO or officer, When evaluated, Then HIGH RESTRICTED is returned")
    void testPepExposure() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setJurisdiction("USA");
        entity.setCompanyRegistrationNumber("REG-12345");

        CorporateOfficerEntity officer = new CorporateOfficerEntity();
        officer.setName("Minister Jane");
        officer.setPep(true);

        UboResolutionDto ubo = new UboResolutionDto(
                "ind-2", "Pep Owner", "USA", new BigDecimal("30.00"), true, 1, "VOTING_EQUITY", true, false, List.of()
        );

        CorporateDocumentEntity doc = new CorporateDocumentEntity();
        doc.setDocumentType("CERTIFICATE_OF_INCORPORATION");
        doc.setVerificationStatus("VERIFIED");

        UboTraversalEngine.TraversalResult tr = new UboTraversalEngine.TraversalResult(List.of(ubo), 1, false, List.of());
        CorporateRiskEngine.RiskEvaluation result = engine.evaluate(entity, List.of(ubo), List.of(officer), List.of(doc), tr);

        assertThat(result.decision()).isEqualTo(ComplianceDecision.RESTRICTED);
        assertThat(result.riskRating()).isEqualTo("HIGH");
        assertThat(result.decisionReason()).contains("PEP Exposure");
    }

    @Test
    @DisplayName("Given score >= 800 without circular ownership, When evaluated, Then HIGH RESTRICTED is returned")
    void testScoreOver800WithoutCircular() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setJurisdiction("USA");
        entity.setCompanyRegistrationNumber("REG-12345");

        CorporateOfficerEntity officer = new CorporateOfficerEntity();
        officer.setName("Officer 1");
        officer.setPep(true); // +250

        UboResolutionDto ubo = new UboResolutionDto(
                "ind-3", "Owner", "USA", new BigDecimal("50.00"), true, 4, "VOTING_EQUITY", true, false, List.of() // +250
        );

        CorporateShareholderDto nomineeSh = new CorporateShareholderDto(
                "SH-NOM", "biz-1", "nom-1", "Nominee Ltd", "CORPORATE", new BigDecimal("50.00"),
                new BigDecimal("50.00"), "ORDINARY", true, "BVI", false, false // +200
        );

        // maxDepth 4 (+150). Total = 100 + 250 + 250 + 200 + 150 = 950 >= 800. circular = false
        UboTraversalEngine.TraversalResult tr = new UboTraversalEngine.TraversalResult(
                List.of(ubo), 4, false, List.of(nomineeSh)
        );
        CorporateRiskEngine.RiskEvaluation result = engine.evaluate(entity, List.of(ubo), List.of(officer), List.of(), tr);

        assertThat(result.decision()).isEqualTo(ComplianceDecision.RESTRICTED);
        assertThat(result.riskRating()).isEqualTo("HIGH");
        assertThat(result.riskScore()).isEqualTo(900);
    }

    @Test
    @DisplayName("Given circular ownership with score < 800, When evaluated, Then HIGH RESTRICTED is returned")
    void testCircularOwnershipWithLowerScore() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setJurisdiction("USA");
        entity.setCompanyRegistrationNumber("REG-12345");

        CorporateOfficerEntity officer = new CorporateOfficerEntity();
        officer.setName("Director");

        UboResolutionDto ubo = new UboResolutionDto(
                "ind-clean", "Owner", "USA", new BigDecimal("50.00"), true, 1, "VOTING_EQUITY", false, false, List.of()
        );

        // Circular true (+300), no PEP, no nominee. Score = 100 + 300 = 400 < 800.
        UboTraversalEngine.TraversalResult tr = new UboTraversalEngine.TraversalResult(
                List.of(ubo), 1, true, List.of()
        );
        CorporateRiskEngine.RiskEvaluation result = engine.evaluate(entity, List.of(ubo), List.of(officer), List.of(), tr);

        assertThat(result.decision()).isEqualTo(ComplianceDecision.RESTRICTED);
        assertThat(result.riskRating()).isEqualTo("HIGH");
        assertThat(result.riskScore()).isEqualTo(400);
    }

    @Test
    @DisplayName("Given articles of association and various document statuses, When evaluated, Then docs are properly verified")
    void testDocumentStatusesAndArticlesOfAssociation() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setJurisdiction("DEU");
        entity.setCompanyRegistrationNumber("REG-88888");

        CorporateOfficerEntity officer = new CorporateOfficerEntity();
        officer.setName("German Director");

        UboResolutionDto ubo = new UboResolutionDto(
                "ind-de", "Hans", "DEU", new BigDecimal("100.00"), true, 1, "VOTING_EQUITY", false, false, List.of()
        );

        CorporateDocumentEntity pendingDoc = new CorporateDocumentEntity();
        pendingDoc.setDocumentType("CERTIFICATE_OF_INCORPORATION");
        pendingDoc.setVerificationStatus("PENDING");

        CorporateDocumentEntity otherDoc = new CorporateDocumentEntity();
        otherDoc.setDocumentType("MEMORANDUM");
        otherDoc.setVerificationStatus("VERIFIED");

        CorporateDocumentEntity articlesDoc = new CorporateDocumentEntity();
        articlesDoc.setDocumentType("ARTICLES_OF_ASSOCIATION");
        articlesDoc.setVerificationStatus("VERIFIED");

        UboTraversalEngine.TraversalResult tr = new UboTraversalEngine.TraversalResult(List.of(ubo), 1, false, List.of());
        CorporateRiskEngine.RiskEvaluation result = engine.evaluate(entity, List.of(ubo), List.of(officer), List.of(pendingDoc, otherDoc, articlesDoc), tr);

        assertThat(result.decision()).isEqualTo(ComplianceDecision.APPROVED);
        assertThat(result.riskRating()).isEqualTo("LOW");
        assertThat(result.riskScore()).isEqualTo(100);
    }

    @Test
    @DisplayName("Given missing UBOs or missing officers, When evaluated, Then MEDIUM PENDING_REVIEW is returned")
    void testMissingUboOrOfficers() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setJurisdiction("USA");
        entity.setCompanyRegistrationNumber("REG-12345");

        CorporateOfficerEntity officer = new CorporateOfficerEntity();
        officer.setName("Officer");

        UboResolutionDto ubo = new UboResolutionDto(
                "ind-1", "Owner", "USA", new BigDecimal("100.00"), true, 1, "VOTING_EQUITY", false, false, List.of()
        );

        UboTraversalEngine.TraversalResult tr = new UboTraversalEngine.TraversalResult(List.of(), 1, false, List.of());

        // Empty UBOs
        CorporateRiskEngine.RiskEvaluation resultNoUbos = engine.evaluate(entity, List.of(), List.of(officer), List.of(), tr);
        assertThat(resultNoUbos.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);

        // Empty Officers
        CorporateRiskEngine.RiskEvaluation resultNoOfficers = engine.evaluate(entity, List.of(ubo), List.of(), List.of(), tr);
        assertThat(resultNoOfficers.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);
    }

    @Test
    @DisplayName("Given null inputs or null directShareholders in traversal, When evaluated, Then handled safely with PENDING_REVIEW")
    void testNullInputs() {
        CorporateRiskEngine.RiskEvaluation resultNullEntity = engine.evaluate(null, null, null, null, null);
        assertThat(resultNullEntity.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);

        // TraversalResult with null directShareholders
        UboTraversalEngine.TraversalResult trNullShareholders = new UboTraversalEngine.TraversalResult(List.of(), 1, false, null);
        CorporateRiskEngine.RiskEvaluation resultNullSh = engine.evaluate(null, null, null, null, trNullShareholders);
        assertThat(resultNullSh.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);

        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setJurisdiction(null);
        entity.setCompanyRegistrationNumber(null);
        CorporateRiskEngine.RiskEvaluation resultNullFields = engine.evaluate(entity, null, null, null, null);
        assertThat(resultNullFields.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);

        entity.setCompanyRegistrationNumber("12"); // Short
        CorporateRiskEngine.RiskEvaluation resultShortReg = engine.evaluate(entity, null, null, null, null);
        assertThat(resultShortReg.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);
    }

    @Test
    @DisplayName("Given valid registration, verified UBOs, officers, and constitutional document, When evaluated, Then LOW APPROVED is returned")
    void testCleanCorporateApproval() {
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setJurisdiction("USA");
        entity.setCompanyRegistrationNumber("REG-12345678");

        CorporateOfficerEntity officer = new CorporateOfficerEntity();
        officer.setName("Clean Director");

        UboResolutionDto ubo = new UboResolutionDto(
                "ind-clean", "Clean Owner", "USA", new BigDecimal("100.00"), true, 1, "VOTING_EQUITY", false, false, List.of()
        );

        CorporateShareholderDto nonNomineeSh = new CorporateShareholderDto(
                "SH-NON-NOM", "biz-1", "clean-1", "Clean Corp", "CORPORATE", new BigDecimal("100.00"),
                new BigDecimal("100.00"), "ORDINARY", false, "USA", false, false
        );

        CorporateDocumentEntity doc = new CorporateDocumentEntity();
        doc.setDocumentType("CERTIFICATE_OF_INCORPORATION");
        doc.setVerificationStatus("VERIFIED");

        UboTraversalEngine.TraversalResult tr = new UboTraversalEngine.TraversalResult(List.of(ubo), 1, false, List.of(nonNomineeSh));
        CorporateRiskEngine.RiskEvaluation result = engine.evaluate(entity, List.of(ubo), List.of(officer), List.of(doc), tr);

        assertThat(result.decision()).isEqualTo(ComplianceDecision.APPROVED);
        assertThat(result.riskRating()).isEqualTo("LOW");
        assertThat(result.riskScore()).isEqualTo(100);
    }
}
