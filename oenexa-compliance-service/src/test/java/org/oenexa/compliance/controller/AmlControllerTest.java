package org.oenexa.compliance.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.AmlAlertDto;
import org.oenexa.compliance.dto.AmlDispositionRequest;
import org.oenexa.compliance.dto.AmlEvaluationRequest;
import org.oenexa.compliance.dto.AmlRuleDto;
import org.oenexa.compliance.dto.AmlTransactionIngestRequest;
import org.oenexa.compliance.dto.SarFilingRequest;
import org.oenexa.compliance.dto.SuspiciousActivityReportDto;
import org.oenexa.compliance.service.AmlMonitoringService;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AmlControllerTest {

    private FakeAmlMonitoringService service;
    private AmlController controller;

    @BeforeEach
    void setUp() {
        service = new FakeAmlMonitoringService();
        controller = new AmlController(service);
    }

    @Test
    @DisplayName("Given valid evaluation request, When evaluateTransaction is called, Then 200 OK with DTO is returned")
    void testEvaluateTransaction() {
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "c-1", "tx-1", new BigDecimal("1000.00"), "USD", null, false, false
        );
        ResponseEntity<ApiResponse<AmlAlertDto>> response = controller.evaluateTransaction(request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().getData().alertId()).isEqualTo("AML-TEST-1");
    }

    @Test
    @DisplayName("Given ingest transaction request, When ingestTransaction is called, Then 200 OK is returned")
    void testIngestTransaction() {
        AmlTransactionIngestRequest request = new AmlTransactionIngestRequest(
                "tx-2", "c-2", "cp-2", "USA", new BigDecimal("500.00"), "USD", "TRANSFER", LocalDateTime.now()
        );
        ResponseEntity<ApiResponse<AmlAlertDto>> response = controller.ingestTransaction(request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().getData().customerId()).isEqualTo("c-2");
    }

    @Test
    @DisplayName("Given alert query parameters, When getAlerts and getAlertById are called, Then list and item are returned")
    void testGetAlerts() {
        ResponseEntity<ApiResponse<List<AmlAlertDto>>> listResp = controller.getAlerts("OPEN", "HIGH", "c-1");
        assertThat(listResp.getBody().getData()).hasSize(1);

        ResponseEntity<ApiResponse<AmlAlertDto>> itemResp = controller.getAlertById("AML-TEST-1");
        assertThat(itemResp.getBody().getData().alertId()).isEqualTo("AML-TEST-1");

        ResponseEntity<ApiResponse<List<AmlAlertDto>>> custResp = controller.getAlertsByCustomer("c-1");
        assertThat(custResp.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given alert disposition request, When updateDisposition is called, Then status is updated")
    void testUpdateDisposition() {
        AmlDispositionRequest request = new AmlDispositionRequest("DISMISSED_FALSE_POSITIVE", "OFF-1", "Normal trade");
        ResponseEntity<ApiResponse<AmlAlertDto>> response = controller.updateDisposition("AML-TEST-1", request);

        assertThat(response.getBody().getData().status()).isEqualTo("DISMISSED_FALSE_POSITIVE");
    }

    @Test
    @DisplayName("Given SAR filing request and legacy fileSar, When endpoints are called, Then SARs are filed")
    void testFileSar() {
        ResponseEntity<ApiResponse<AmlAlertDto>> legacyResp = controller.fileSar("AML-TEST-1", "Notes");
        assertThat(legacyResp.getBody().getData().sarFiled()).isTrue();

        SarFilingRequest request = new SarFilingRequest(
                "AML-TEST-1", "FINCEN_US", "INITIAL", "Bad Actor", "EIN-1", "Miami", "Structuring", "OFF-2", "Urgent"
        );
        ResponseEntity<ApiResponse<SuspiciousActivityReportDto>> officialResp = controller.fileOfficialSar(request);
        assertThat(officialResp.getBody().getData().sarId()).isEqualTo("SAR-TEST-1");
    }

    @Test
    @DisplayName("Given SAR queries, When getAllSars, getSarById, and exportSarXml are called, Then responses match")
    void testSarEndpoints() {
        ResponseEntity<ApiResponse<List<SuspiciousActivityReportDto>>> allResp = controller.getAllSars();
        assertThat(allResp.getBody().getData()).hasSize(1);

        ResponseEntity<ApiResponse<SuspiciousActivityReportDto>> byIdResp = controller.getSarById("SAR-TEST-1");
        assertThat(byIdResp.getBody().getData().sarId()).isEqualTo("SAR-TEST-1");

        ResponseEntity<String> xmlResp = controller.exportSarXml("SAR-TEST-1");
        assertThat(xmlResp.getBody()).contains("<FinCEN_BSAR_111");
    }

    @Test
    @DisplayName("Given rule query, When getActiveRules is called, Then rules list is returned")
    void testGetActiveRules() {
        ResponseEntity<ApiResponse<List<AmlRuleDto>>> rulesResp = controller.getActiveRules();
        assertThat(rulesResp.getBody().getData()).hasSize(1);
    }

    public static class FakeAmlMonitoringService implements AmlMonitoringService {
        private final AmlAlertDto sampleAlert = new AmlAlertDto(
                "AML-TEST-1", "c-1", AmlPatternType.STRUCTURING, new BigDecimal("9500.00"),
                "USD", "tx-1", "HIGH", "OPEN", false, null, "Structuring detected", LocalDateTime.now()
        );

        private final SuspiciousActivityReportDto sampleSar = new SuspiciousActivityReportDto(
                "SAR-TEST-1", "AML-TEST-1", "c-1", "FINCEN_US", "INITIAL", "SUBMITTED",
                "Bad Actor", "EIN-1", "Miami", new BigDecimal("9500.00"), "USD",
                "Summary narrative", "<FinCEN_BSAR_111>sample</FinCEN_BSAR_111>",
                "OFF-1", "Notes", "sig", LocalDateTime.now()
        );

        @Override
        public AmlAlertDto evaluateTransaction(AmlEvaluationRequest request) {
            return sampleAlert;
        }

        @Override
        public AmlAlertDto ingestTransaction(AmlTransactionIngestRequest request) {
            return new AmlAlertDto(
                    "AML-TEST-2", request.customerId(), AmlPatternType.UNUSUAL_VOLUME, request.amount(),
                    request.currency(), request.transactionId(), "MEDIUM", "OPEN", false, null, "Ingested", LocalDateTime.now()
            );
        }

        @Override
        public AmlAlertDto fileSarReport(String alertId, String officerNotes) {
            return new AmlAlertDto(
                    alertId, "c-1", AmlPatternType.STRUCTURING, new BigDecimal("9500.00"),
                    "USD", "tx-1", "HIGH", "REPORTED_SAR", true, "SAR-1", "Filed: " + officerNotes, LocalDateTime.now()
            );
        }

        @Override
        public SuspiciousActivityReportDto fileOfficialSar(SarFilingRequest request) {
            return sampleSar;
        }

        @Override
        public AmlAlertDto updateDisposition(String alertId, AmlDispositionRequest request) {
            return new AmlAlertDto(
                    alertId, "c-1", AmlPatternType.STRUCTURING, new BigDecimal("9500.00"),
                    "USD", "tx-1", "HIGH", request.disposition(), false, null, "Disposed", LocalDateTime.now()
            );
        }

        @Override
        public List<AmlAlertDto> getAlerts(String status, String severity, String customerId) {
            return List.of(sampleAlert);
        }

        @Override
        public AmlAlertDto getAlertById(String alertId) {
            return sampleAlert;
        }

        @Override
        public List<AmlAlertDto> getAlertsByCustomer(String customerId) {
            return List.of(sampleAlert);
        }

        @Override
        public List<SuspiciousActivityReportDto> getAllSars() {
            return List.of(sampleSar);
        }

        @Override
        public SuspiciousActivityReportDto getSarById(String sarId) {
            return sampleSar;
        }

        @Override
        public String exportSarXml(String sarId) {
            return sampleSar.rawFilingXml();
        }

        @Override
        public List<AmlRuleDto> getActiveRules() {
            return List.of(new AmlRuleDto(
                    "RULE-1", "Structuring Rule", AmlPatternType.STRUCTURING,
                    new BigDecimal("9000.00"), 24, true, "HIGH", "Description"
            ));
        }
    }
}
