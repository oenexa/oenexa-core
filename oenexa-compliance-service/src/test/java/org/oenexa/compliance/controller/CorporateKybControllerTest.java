package org.oenexa.compliance.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.CorporateDocumentDto;
import org.oenexa.compliance.dto.CorporateKybDto;
import org.oenexa.compliance.dto.CorporateKybRequest;
import org.oenexa.compliance.dto.CorporateOfficerDto;
import org.oenexa.compliance.dto.CorporateShareholderDto;
import org.oenexa.compliance.dto.CorporateTreeSummaryDto;
import org.oenexa.compliance.dto.UboResolutionDto;
import org.oenexa.compliance.service.CorporateKybService;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class CorporateKybControllerTest {

    private FakeCorporateKybService fakeService;
    private CorporateKybController controller;

    @BeforeEach
    void setUp() {
        fakeService = new FakeCorporateKybService();
        controller = new CorporateKybController(fakeService);
    }

    @Test
    @DisplayName("Given verify request, When verifyBusiness is called, Then success response is returned")
    void testVerifyBusiness() {
        CorporateKybRequest request = new CorporateKybRequest("biz-1", "REG-123456", "Oenexa Ltd", "USA", "{}", true);
        ResponseEntity<ApiResponse<CorporateKybDto>> response = controller.verifyBusiness(request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().getData().businessId()).isEqualTo("biz-1");
        assertThat(response.getBody().getData().decision()).isEqualTo(ComplianceDecision.APPROVED);
    }

    @Test
    @DisplayName("Given onboard request, When onboardBusiness is called, Then success response is returned")
    void testOnboardBusiness() {
        CorporateKybRequest request = new CorporateKybRequest(
                "biz-2", "REG-99999", "Fintech Global Inc", "GBR", "Companies House",
                "TAX-GB-1", "1 London Wall", "PRIVATE_LIMITED", "FINANCIAL_SERVICES", "{}", true
        );
        ResponseEntity<ApiResponse<CorporateKybDto>> response = controller.onboardBusiness(request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().getData().legalName()).isEqualTo("Fintech Global Inc");
    }

    @Test
    @DisplayName("Given businessId, When getBusinessKyb is called, Then profile is returned")
    void testGetBusinessKyb() {
        ResponseEntity<ApiResponse<CorporateKybDto>> response = controller.getBusinessKyb("biz-1");

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().getData().businessId()).isEqualTo("biz-1");
    }

    @Test
    @DisplayName("Given businessId, When getOwnershipTree is called, Then corporate tree is returned")
    void testGetOwnershipTree() {
        ResponseEntity<ApiResponse<CorporateTreeSummaryDto>> response = controller.getOwnershipTree("biz-1");

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().getData().identifiedUbos()).hasSize(1);
    }

    @Test
    @DisplayName("Given officer request, When addOfficer and getOfficers are called, Then responses match")
    void testOfficersEndpoints() {
        CorporateOfficerDto officer = new CorporateOfficerDto(
                "OFF-1", "biz-1", "Jane Doe", "DIRECTOR", "1980-01-01", "USA", "USA", false, false, false
        );
        ResponseEntity<ApiResponse<CorporateOfficerDto>> addResp = controller.addOfficer("biz-1", officer);
        assertThat(addResp.getBody().getData().name()).isEqualTo("Jane Doe");

        ResponseEntity<ApiResponse<List<CorporateOfficerDto>>> getResp = controller.getOfficers("biz-1");
        assertThat(getResp.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given shareholder request, When addShareholder and getShareholders are called, Then responses match")
    void testShareholdersEndpoints() {
        CorporateShareholderDto sh = new CorporateShareholderDto(
                "SH-1", "biz-1", "ind-1", "Bob Smith", "INDIVIDUAL", new BigDecimal("50.00"), "USA", false, false
        );
        ResponseEntity<ApiResponse<CorporateShareholderDto>> addResp = controller.addShareholder("biz-1", sh);
        assertThat(addResp.getBody().getData().ownerName()).isEqualTo("Bob Smith");

        ResponseEntity<ApiResponse<List<CorporateShareholderDto>>> getResp = controller.getShareholders("biz-1");
        assertThat(getResp.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given document request, When addDocument and getDocuments are called, Then responses match")
    void testDocumentsEndpoints() {
        CorporateDocumentDto doc = new CorporateDocumentDto(
                "DOC-1", "biz-1", "CERTIFICATE_OF_INCORPORATION", "REF-100", "State of Delaware", "USA"
        );
        ResponseEntity<ApiResponse<CorporateDocumentDto>> addResp = controller.addDocument("biz-1", doc);
        assertThat(addResp.getBody().getData().documentType()).isEqualTo("CERTIFICATE_OF_INCORPORATION");

        ResponseEntity<ApiResponse<List<CorporateDocumentDto>>> getResp = controller.getDocuments("biz-1");
        assertThat(getResp.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given businessId, When evaluateDecision is called, Then evaluated decision is returned")
    void testEvaluateDecision() {
        ResponseEntity<ApiResponse<CorporateKybDto>> response = controller.evaluateDecision("biz-1");

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().getData().decision()).isEqualTo(ComplianceDecision.APPROVED);
    }

    public static class FakeCorporateKybService implements CorporateKybService {
        private final List<CorporateOfficerDto> officers = new ArrayList<>();
        private final List<CorporateShareholderDto> shareholders = new ArrayList<>();
        private final List<CorporateDocumentDto> documents = new ArrayList<>();

        @Override
        public CorporateKybDto verifyBusiness(CorporateKybRequest request) {
            return new CorporateKybDto(
                    request.businessId(), request.companyRegistrationNumber(), request.legalName(),
                    request.jurisdiction(), true, true, true, request.uboDetails(), "LOW",
                    ComplianceDecision.APPROVED, LocalDateTime.now()
            );
        }

        @Override
        public CorporateKybDto onboardBusiness(CorporateKybRequest request) {
            return new CorporateKybDto(
                    request.businessId(), request.companyRegistrationNumber(), request.legalName(),
                    request.jurisdiction(), true, true, true, request.uboDetails(), "LOW",
                    ComplianceDecision.APPROVED, LocalDateTime.now(), request.tradeRegistryName(),
                    request.taxId(), request.businessType(), request.industryCategory(), 100,
                    "Verified successfully", "SIG-TEST", List.of()
            );
        }

        @Override
        public CorporateKybDto getBusinessKyb(String businessId) {
            return new CorporateKybDto(
                    businessId, "REG-123456", "Oenexa Holdings", "USA", true, true, true,
                    "{}", "LOW", ComplianceDecision.APPROVED, LocalDateTime.now()
            );
        }

        @Override
        public CorporateTreeSummaryDto traverseCorporateTree(String businessId) {
            return new CorporateTreeSummaryDto(
                    businessId, "Oenexa Holdings", "USA", 1, 1, 1, false,
                    List.of(new UboResolutionDto("ind-1", "John Doe", "USA", new BigDecimal("50.00"), true, 1, "VOTING_EQUITY", false, false, List.of("Direct"))),
                    officers, shareholders
            );
        }

        @Override
        public CorporateOfficerDto addOfficer(CorporateOfficerDto dto) {
            officers.add(dto);
            return dto;
        }

        @Override
        public List<CorporateOfficerDto> getOfficers(String businessId) {
            return officers.isEmpty()
                    ? List.of(new CorporateOfficerDto("OFF-1", businessId, "Jane Doe", "DIRECTOR", "1980-01-01", "USA", "USA", false, false, false))
                    : officers;
        }

        @Override
        public CorporateShareholderDto addShareholder(CorporateShareholderDto dto) {
            shareholders.add(dto);
            return dto;
        }

        @Override
        public List<CorporateShareholderDto> getShareholders(String businessId) {
            return shareholders.isEmpty()
                    ? List.of(new CorporateShareholderDto("SH-1", businessId, "ind-1", "Bob Smith", "INDIVIDUAL", new BigDecimal("50.00"), "USA", false, false))
                    : shareholders;
        }

        @Override
        public CorporateDocumentDto addDocument(CorporateDocumentDto dto) {
            documents.add(dto);
            return dto;
        }

        @Override
        public List<CorporateDocumentDto> getDocuments(String businessId) {
            return documents.isEmpty()
                    ? List.of(new CorporateDocumentDto("DOC-1", businessId, "CERTIFICATE_OF_INCORPORATION", "REF-100", "Delaware", "USA"))
                    : documents;
        }

        @Override
        public CorporateKybDto evaluateBusinessDecision(String businessId) {
            return new CorporateKybDto(
                    businessId, "REG-123456", "Oenexa Holdings", "USA", true, true, true,
                    "{}", "LOW", ComplianceDecision.APPROVED, LocalDateTime.now(), "Delaware",
                    "TAX-1", "LLC", "TECH", 100, "Clean profile", "SIG-EVAL", List.of()
            );
        }
    }
}
