package org.oenexa.compliance.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.FraudType;
import org.oenexa.common.constant.KycVerificationLevel;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.compliance.dto.*;
import org.oenexa.compliance.service.*;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ComplianceControllersTest {

    @Test
    @DisplayName("Given valid evaluation request, When GatekeeperController evaluates, Then success ApiResponse is returned")
    void testGatekeeperController() {
        ComplianceGatekeeperService service = request -> ComplianceEvaluationResult.approved(
                "eval-1", request.customerId(), "corr-1", 950, KycVerificationLevel.L2_VERIFIED, "sig"
        );
        ComplianceGatekeeperController controller = new ComplianceGatekeeperController(service);

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "c-1", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null
        );
        ResponseEntity<ApiResponse<ComplianceEvaluationResult>> response = controller.evaluateAccess(request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().approved()).isTrue();
    }

    @Test
    @DisplayName("Given trust request, When TrustEngineController evaluates and gets, Then responses match")
    void testTrustEngineController() {
        TrustEngineService service = new TrustEngineService() {
            @Override
            public TrustScoreResponse evaluateAndRecordTrust(TrustScoreRequest request) {
                return new TrustScoreResponse(
                        request.customerId(), 850, TrustTier.LOW_RISK, 850, 850, 50, 50, 0, 850, 850, "sig", LocalDateTime.now()
                );
            }

            @Override
            public TrustScoreResponse getTrustProfile(String customerId) {
                return new TrustScoreResponse(
                        customerId, 850, TrustTier.LOW_RISK, 850, 850, 50, 50, 0, 850, 850, "sig", LocalDateTime.now()
                );
            }
        };
        TrustEngineController controller = new TrustEngineController(service);

        ResponseEntity<ApiResponse<TrustScoreResponse>> evalResp = controller.evaluateTrust(
                new TrustScoreRequest("c-2", 850, 850, 50, 50, 0, 850, 850)
        );
        assertThat(evalResp.getBody().getData().trustScore()).isEqualTo(850);

        ResponseEntity<ApiResponse<TrustScoreResponse>> getResp = controller.getTrustProfile("c-2");
        assertThat(getResp.getBody().getData().customerId()).isEqualTo("c-2");
    }

    @Test
    @DisplayName("Given AML request, When AmlController evaluates, files SAR, and gets, Then responses match")
    void testAmlController() {
        AmlMonitoringService service = new AmlMonitoringService() {
            @Override
            public AmlAlertDto evaluateTransaction(AmlEvaluationRequest request) {
                return new AmlAlertDto(
                        "AML-1", request.customerId(), AmlPatternType.STRUCTURING, request.amount(),
                        request.currency(), request.transactionId(), "HIGH", "OPEN", false, null, "Structuring", LocalDateTime.now()
                );
            }

            @Override
            public AmlAlertDto fileSarReport(String alertId, String officerNotes) {
                return new AmlAlertDto(
                        alertId, "c-3", AmlPatternType.STRUCTURING, new BigDecimal("9500.00"),
                        "USD", "tx-3", "HIGH", "REPORTED_SAR", true, "SAR-1", "Filed", LocalDateTime.now()
                );
            }

            @Override
            public List<AmlAlertDto> getAlertsByCustomer(String customerId) {
                return List.of(new AmlAlertDto(
                        "AML-1", customerId, AmlPatternType.STRUCTURING, new BigDecimal("9500.00"),
                        "USD", "tx-3", "HIGH", "OPEN", false, null, "Structuring", LocalDateTime.now()
                ));
            }
        };
        AmlController controller = new AmlController(service);

        ResponseEntity<ApiResponse<AmlAlertDto>> eval = controller.evaluateTransaction(
                new AmlEvaluationRequest("c-3", "tx-3", new BigDecimal("9500.00"), "USD", null, false, false)
        );
        assertThat(eval.getBody().getData().alertId()).isEqualTo("AML-1");

        ResponseEntity<ApiResponse<AmlAlertDto>> sar = controller.fileSar("AML-1", "Notes");
        assertThat(sar.getBody().getData().sarFiled()).isTrue();

        ResponseEntity<ApiResponse<List<AmlAlertDto>>> list = controller.getAlertsByCustomer("c-3");
        assertThat(list.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given Fraud request, When FraudController screens and gets, Then responses match")
    void testFraudController() {
        FraudDetectionService service = new FraudDetectionService() {
            @Override
            public FraudScreeningResponse screenForFraud(FraudScreeningRequest request) {
                return new FraudScreeningResponse(
                        "F-1", request.customerId(), 800, FraudType.DEEPFAKE, false, true, false, false,
                        "FREEZE", "DEEPFAKE", LocalDateTime.now()
                );
            }

            @Override
            public List<FraudScreeningResponse> getAssessmentsByCustomer(String customerId) {
                return List.of(new FraudScreeningResponse(
                        "F-1", customerId, 800, FraudType.DEEPFAKE, false, true, false, false,
                        "FREEZE", "DEEPFAKE", LocalDateTime.now()
                ));
            }
        };
        FraudController controller = new FraudController(service);

        ResponseEntity<ApiResponse<FraudScreeningResponse>> resp = controller.screenForFraud(
                new FraudScreeningRequest("c-4", "a@b.com", "1.1.1.1", "fp", false, true, false, false)
        );
        assertThat(resp.getBody().getData().fraudScore()).isEqualTo(800);

        ResponseEntity<ApiResponse<List<FraudScreeningResponse>>> list = controller.getAssessments("c-4");
        assertThat(list.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given Blockchain request, When BlockchainComplianceController screens, Then response matches")
    void testBlockchainComplianceController() {
        BlockchainComplianceService service = request -> new BlockchainScreeningResponse(
                "BC-1", request.walletAddress(), request.network(), 15,
                BlockchainRiskCategory.LOW, false, false, false, false, false, "CLEAN", LocalDateTime.now()
        );
        BlockchainComplianceController controller = new BlockchainComplianceController(service);

        ResponseEntity<ApiResponse<BlockchainScreeningResponse>> resp = controller.screenWallet(
                new BlockchainScreeningRequest("0x123", "ETHEREUM", false, false, false)
        );
        assertThat(resp.getBody().getData().riskCategory()).isEqualTo(BlockchainRiskCategory.LOW);
    }

    @Test
    @DisplayName("Given Device request, When DeviceIntelligenceController records and gets, Then response matches")
    void testDeviceIntelligenceController() {
        DeviceIntelligenceService service = new DeviceIntelligenceService() {
            @Override
            public DeviceIntelligenceDto recordDeviceTelemetry(DeviceTelemetryRequest request) {
                return new DeviceIntelligenceDto(
                        request.deviceId(), request.customerId(), "fp", "fp", "Linux",
                        false, false, false, false, false, 1000, LocalDateTime.now()
                );
            }

            @Override
            public List<DeviceIntelligenceDto> getDeviceTelemetryByCustomer(String customerId) {
                return List.of(new DeviceIntelligenceDto(
                        "d-1", customerId, "fp", "fp", "Linux",
                        false, false, false, false, false, 1000, LocalDateTime.now()
                ));
            }
        };
        DeviceIntelligenceController controller = new DeviceIntelligenceController(service);

        ResponseEntity<ApiResponse<DeviceIntelligenceDto>> rec = controller.recordTelemetry(
                new DeviceTelemetryRequest("d-1", "c-5", "fp", "fp", "Linux", false, false, false, false, false)
        );
        assertThat(rec.getBody().getData().deviceTrustScore()).isEqualTo(1000);

        ResponseEntity<ApiResponse<List<DeviceIntelligenceDto>>> get = controller.getTelemetry("c-5");
        assertThat(get.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given KYB request, When CorporateKybController verifies and gets, Then response matches")
    void testCorporateKybController() {
        CorporateKybService service = new CorporateKybService() {
            @Override
            public CorporateKybDto verifyBusiness(CorporateKybRequest request) {
                return new CorporateKybDto(
                        request.businessId(), request.companyRegistrationNumber(), request.legalName(),
                        request.jurisdiction(), true, true, true, "{}", "LOW", ComplianceDecision.APPROVED, LocalDateTime.now()
                );
            }

            @Override
            public CorporateKybDto getBusinessKyb(String businessId) {
                return new CorporateKybDto(
                        businessId, "REG-1", "Corp", "USA", true, true, true, "{}", "LOW", ComplianceDecision.APPROVED, LocalDateTime.now()
                );
            }
        };
        CorporateKybController controller = new CorporateKybController(service);

        ResponseEntity<ApiResponse<CorporateKybDto>> ver = controller.verifyBusiness(
                new CorporateKybRequest("b-1", "REG-1", "Corp", "USA", "{}", true)
        );
        assertThat(ver.getBody().getData().decision()).isEqualTo(ComplianceDecision.APPROVED);

        ResponseEntity<ApiResponse<CorporateKybDto>> get = controller.getBusinessKyb("b-1");
        assertThat(get.getBody().getData().businessId()).isEqualTo("b-1");
    }

    @Test
    @DisplayName("Given Case request, When ComplianceCaseController creates, progresses and gets, Then response matches")
    void testComplianceCaseController() {
        CaseManagementService service = new CaseManagementService() {
            @Override
            public ComplianceCaseDto createCase(String customerId, String priority, String reason) {
                return new ComplianceCaseDto(
                        "CASE-1", customerId, ComplianceCaseStatus.OPEN, null, priority, reason, null, null, null, LocalDateTime.now(), LocalDateTime.now()
                );
            }

            @Override
            public ComplianceCaseDto progressCase(CaseActionRequest request) {
                return new ComplianceCaseDto(
                        request.caseId(), "c-6", request.targetStatus(), request.assignedOfficer(), "HIGH", "Reason",
                        request.decision(), request.decisionNotes(), request.sarReference(), LocalDateTime.now(), LocalDateTime.now()
                );
            }

            @Override
            public ComplianceCaseDto getCase(String caseId) {
                return new ComplianceCaseDto(
                        caseId, "c-6", ComplianceCaseStatus.OPEN, null, "HIGH", "Reason", null, null, null, LocalDateTime.now(), LocalDateTime.now()
                );
            }

            @Override
            public List<ComplianceCaseDto> getCasesByCustomer(String customerId) {
                return List.of(new ComplianceCaseDto(
                        "CASE-1", customerId, ComplianceCaseStatus.OPEN, null, "HIGH", "Reason", null, null, null, LocalDateTime.now(), LocalDateTime.now()
                ));
            }
        };
        ComplianceCaseController controller = new ComplianceCaseController(service);

        ResponseEntity<ApiResponse<ComplianceCaseDto>> cr = controller.createCase("c-6", "HIGH", "Reason");
        assertThat(cr.getBody().getData().caseId()).isEqualTo("CASE-1");

        ResponseEntity<ApiResponse<ComplianceCaseDto>> pr = controller.progressCase(
                new CaseActionRequest("CASE-1", ComplianceCaseStatus.ASSIGNED, "officer", null, null, null)
        );
        assertThat(pr.getBody().getData().status()).isEqualTo(ComplianceCaseStatus.ASSIGNED);

        ResponseEntity<ApiResponse<ComplianceCaseDto>> get = controller.getCase("CASE-1");
        assertThat(get.getBody().getData().caseId()).isEqualTo("CASE-1");

        ResponseEntity<ApiResponse<List<ComplianceCaseDto>>> list = controller.getCasesByCustomer("c-6");
        assertThat(list.getBody().getData()).hasSize(1);
    }
}
