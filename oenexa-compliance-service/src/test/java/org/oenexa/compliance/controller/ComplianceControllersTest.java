package org.oenexa.compliance.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ComplianceControllersTest {

    @Test
    @DisplayName("Given valid evaluation request, When GatekeeperController evaluates, assesses, and gets history, Then success ApiResponse is returned")
    void testGatekeeperController() {
        ComplianceGatekeeperService service = new ComplianceGatekeeperService() {
            @Override
            public ComplianceEvaluationResult evaluateAccess(GoldenRuleEvaluationRequest request) {
                return ComplianceEvaluationResult.approved(
                        "eval-1", request.customerId(), "corr-1", 950, KycVerificationLevel.L2_VERIFIED, "sig"
                );
            }

            @Override
            public ComplianceEvaluationResult assessAccess(GoldenRuleEvaluationRequest request) {
                return evaluateAccess(request);
            }

            @Override
            public List<GatekeeperEvaluationDto> getEvaluationsByCustomer(String customerId) {
                return List.of(new GatekeeperEvaluationDto(
                        "eval-1", customerId, "corr-1", "TRADING", new BigDecimal("100.00"),
                        "USD", null, null, null, true, ComplianceDecision.APPROVED, 950,
                        TrustTier.TRUSTED, KycVerificationLevel.L2_VERIFIED, true, true, 50, 50,
                        BlockchainRiskCategory.LOW, List.of(), "sig", LocalDateTime.now()
                ));
            }
        };
        ComplianceGatekeeperController controller = new ComplianceGatekeeperController(service);

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "c-1", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null
        );
        ResponseEntity<ApiResponse<ComplianceEvaluationResult>> response = controller.evaluateAccess(request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().approved()).isTrue();

        ResponseEntity<ApiResponse<ComplianceEvaluationResult>> assessResp = controller.assessAccess(request);
        assertThat(assessResp.getStatusCode().is2xxSuccessful()).isTrue();

        ResponseEntity<ApiResponse<List<GatekeeperEvaluationDto>>> histResp = controller.getHistory("c-1");
        assertThat(histResp.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given trust request, When TrustEngineController evaluates, dynamically evaluates, and gets profile, Then responses match")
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

            @Override
            public TrustScoreResponse evaluateTrustDynamically(String customerId) {
                return getTrustProfile(customerId);
            }
        };
        TrustEngineController controller = new TrustEngineController(service);

        ResponseEntity<ApiResponse<TrustScoreResponse>> evalResp = controller.evaluateTrust(
                new TrustScoreRequest("c-2", 850, 850, 50, 50, 0, 850, 850)
        );
        assertThat(evalResp.getBody().getData().trustScore()).isEqualTo(850);

        ResponseEntity<ApiResponse<TrustScoreResponse>> dynResp = controller.evaluateTrustDynamically("c-2");
        assertThat(dynResp.getBody().getData().trustScore()).isEqualTo(850);

        ResponseEntity<ApiResponse<TrustScoreResponse>> getResp = controller.getTrustProfile("c-2");
        assertThat(getResp.getBody().getData().customerId()).isEqualTo("c-2");
    }

    @Test
    @DisplayName("Given AML request, When AmlController evaluates, files SAR, and gets, Then responses match")
    void testAmlController() {
        AmlMonitoringService service = new AmlControllerTest.FakeAmlMonitoringService();
        AmlController controller = new AmlController(service);

        ResponseEntity<ApiResponse<AmlAlertDto>> eval = controller.evaluateTransaction(
                new AmlEvaluationRequest("c-3", "tx-3", new BigDecimal("9500.00"), "USD", null, false, false)
        );
        assertThat(eval.getBody().getData().alertId()).isEqualTo("AML-TEST-1");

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

            @Override
            public TransactionFraudEvaluationResponse evaluateTransactionFraud(TransactionFraudEvaluationRequest request) {
                return new TransactionFraudEvaluationResponse(
                        "F-TX-1", request.customerId(), request.transactionId(), 750,
                        FraudRiskTier.HIGH, FraudAction.MANUAL_REVIEW,
                        FraudType.TRANSACTION_FRAUD, List.of("SUSPICIOUS_CARD_ATTEMPT_VELOCITY"),
                        Map.of("CARDING_VELOCITY", 250), "SIG-123", LocalDateTime.now()
                );
            }

            @Override
            public AccountTakeoverEvaluationResponse evaluateAccountTakeover(AccountTakeoverEvaluationRequest request) {
                return new AccountTakeoverEvaluationResponse(
                        "F-ATO-1", request.customerId(), 650,
                        FraudRiskTier.HIGH, FraudAction.MANUAL_REVIEW,
                        true, List.of("SIMULTANEOUS_NEW_DEVICE_AND_NEW_IP"), "SIG-456", LocalDateTime.now()
                );
            }

            @Override
            public TransactionFraudEvaluationResponse getAssessmentById(String assessmentId) {
                return new TransactionFraudEvaluationResponse(
                        assessmentId, "c-4", "tx-99", 750,
                        FraudRiskTier.HIGH, FraudAction.MANUAL_REVIEW,
                        FraudType.TRANSACTION_FRAUD, List.of("SUSPICIOUS_CARD_ATTEMPT_VELOCITY"),
                        Map.of("CARDING_VELOCITY", 250), "SIG-123", LocalDateTime.now()
                );
            }
        };
        FraudController controller = new FraudController(service);

        ResponseEntity<ApiResponse<FraudScreeningResponse>> resp = controller.screenForFraud(
                new FraudScreeningRequest("c-4", "a@b.com", "1.1.1.1", "fp", false, true, false, false)
        );
        assertThat(resp.getBody().getData().fraudScore()).isEqualTo(800);

        ResponseEntity<ApiResponse<List<FraudScreeningResponse>>> list = controller.getAssessments("c-4");
        assertThat(list.getBody().getData()).hasSize(1);

        ResponseEntity<ApiResponse<TransactionFraudEvaluationResponse>> txResp = controller.evaluateTransactionFraud(
                new TransactionFraudEvaluationRequest("c-4", "tx-1", new BigDecimal("100.0"), "USD", "CARD_CHARGE", "1.1.1.1", "fp", "US", "US")
        );
        assertThat(txResp.getBody().getData().fraudScore()).isEqualTo(750);

        ResponseEntity<ApiResponse<AccountTakeoverEvaluationResponse>> atoResp = controller.evaluateAccountTakeover(
                new AccountTakeoverEvaluationRequest("c-4", "1.1.1.1", "fp", true, true, "WITHDRAWAL")
        );
        assertThat(atoResp.getBody().getData().atoScore()).isEqualTo(650);

        ResponseEntity<ApiResponse<TransactionFraudEvaluationResponse>> byIdResp = controller.getAssessmentById("F-TX-1");
        assertThat(byIdResp.getBody().getData().assessmentId()).isEqualTo("F-TX-1");
    }

    @Test
    @DisplayName("Given Blockchain request, When BlockchainComplianceController screens, Then response matches")
    void testBlockchainComplianceController() {
        BlockchainComplianceService service = new BlockchainComplianceControllerTest.FakeBlockchainComplianceService();
        TravelRuleService travelRuleService = new BlockchainComplianceControllerTest.FakeTravelRuleService();
        BlockchainComplianceController controller = new BlockchainComplianceController(service, travelRuleService);

        ResponseEntity<ApiResponse<BlockchainScreeningResponse>> resp = controller.screenWallet(
                new BlockchainScreeningRequest("0x123", "ETHEREUM", false, false, false)
        );
        assertThat(resp.getBody().getData().riskCategory()).isEqualTo(BlockchainRiskCategory.LOW);
    }

    @Test
    @DisplayName("Given Device request, When DeviceIntelligenceController records and gets, Then response matches")
    void testDeviceIntelligenceController() {
        DeviceIntelligenceService service = new DeviceIntelligenceControllerTest.FakeDeviceIntelligenceService();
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
        CorporateKybService service = new CorporateKybControllerTest.FakeCorporateKybService();
        CorporateKybController controller = new CorporateKybController(service);

        ResponseEntity<ApiResponse<CorporateKybDto>> ver = controller.verifyBusiness(
                new CorporateKybRequest("b-1", "REG-1", "Corp", "USA", "{}", true)
        );
        assertThat(ver.getBody().getData().decision()).isEqualTo(ComplianceDecision.APPROVED);

        ResponseEntity<ApiResponse<CorporateKybDto>> get = controller.getBusinessKyb("b-1");
        assertThat(get.getBody().getData().businessId()).isEqualTo("b-1");
    }

    @Test
    @DisplayName("Given Case request, When ComplianceCaseController creates, progresses, attaches evidence, notes, and links SAR, Then response matches")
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

            @Override
            public EvidenceAttachmentDto addEvidence(AddEvidenceRequest request) {
                return new EvidenceAttachmentDto(
                        "EVD-1", request.caseId(), request.fileName(), request.fileType(),
                        request.fileHashSha256(), request.fileSizeBytes(), request.storageUri(),
                        request.uploaderOfficerId(), request.description(), "SIG-EVD", LocalDateTime.now()
                );
            }

            @Override
            public List<EvidenceAttachmentDto> getEvidenceByCase(String caseId) {
                return List.of(new EvidenceAttachmentDto(
                        "EVD-1", caseId, "passport.pdf", EvidenceType.ID_DOCUMENT,
                        "hash", 1024L, "s3://vault/1", "officer-1", "memo", "SIG-EVD", LocalDateTime.now()
                ));
            }

            @Override
            public CaseTimelineEntryDto addCaseNote(AddCaseNoteRequest request) {
                return new CaseTimelineEntryDto(
                        "TL-1", request.caseId(), CaseTimelineEventType.NOTE_ADDED,
                        request.officerId(), null, null, request.notes(), "SIG-TL", LocalDateTime.now()
                );
            }

            @Override
            public List<CaseTimelineEntryDto> getTimelineByCase(String caseId) {
                return List.of(new CaseTimelineEntryDto(
                        "TL-1", caseId, CaseTimelineEventType.CASE_CREATED,
                        "SYSTEM", null, "OPEN", "Initial case", "SIG-TL", LocalDateTime.now()
                ));
            }

            @Override
            public ComplianceCaseDto linkRegulatoryFiling(RegulatoryFilingLinkRequest request) {
                return new ComplianceCaseDto(
                        request.caseId(), "c-6", ComplianceCaseStatus.INVESTIGATING, "officer-1", "HIGH", "Reason",
                        ComplianceDecision.REJECTED, "SAR linked", request.sarReference(),
                        request.regulatoryAgency(), request.filingStatus(), "SIG-SAR", 1, 1,
                        LocalDateTime.now(), LocalDateTime.now()
                );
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

        ResponseEntity<ApiResponse<EvidenceAttachmentDto>> evdResp = controller.addEvidence(
                "CASE-1", new AddEvidenceRequest("CASE-1", "doc.pdf", EvidenceType.ID_DOCUMENT, "h1", 100L, "uri", "off-1", "desc")
        );
        assertThat(evdResp.getBody().getData().attachmentId()).isEqualTo("EVD-1");

        ResponseEntity<ApiResponse<List<EvidenceAttachmentDto>>> evdList = controller.getEvidenceByCase("CASE-1");
        assertThat(evdList.getBody().getData()).hasSize(1);

        ResponseEntity<ApiResponse<CaseTimelineEntryDto>> noteResp = controller.addCaseNote(
                "CASE-1", new AddCaseNoteRequest("CASE-1", "off-1", "Test note")
        );
        assertThat(noteResp.getBody().getData().timelineId()).isEqualTo("TL-1");

        ResponseEntity<ApiResponse<List<CaseTimelineEntryDto>>> tlList = controller.getTimelineByCase("CASE-1");
        assertThat(tlList.getBody().getData()).hasSize(1);

        ResponseEntity<ApiResponse<ComplianceCaseDto>> sarResp = controller.linkRegulatoryFiling(
                "CASE-1", new RegulatoryFilingLinkRequest("CASE-1", "SAR-999", "off-1", "FinCEN filed")
        );
        assertThat(sarResp.getBody().getData().sarReference()).isEqualTo("SAR-999");
    }
}
