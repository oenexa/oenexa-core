package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.AmlAlertDto;
import org.oenexa.compliance.dto.AmlDispositionRequest;
import org.oenexa.compliance.dto.AmlEvaluationRequest;
import org.oenexa.compliance.dto.AmlRuleDto;
import org.oenexa.compliance.dto.AmlTransactionIngestRequest;
import org.oenexa.compliance.dto.SarFilingRequest;
import org.oenexa.compliance.dto.SuspiciousActivityReportDto;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.AmlRuleConfigurationEntity;
import org.oenexa.compliance.entity.AmlTransactionSnapshotEntity;
import org.oenexa.compliance.entity.SuspiciousActivityReportEntity;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;
import org.oenexa.compliance.service.fake.FakeAmlRepositories.FakeAmlAlertRepository;
import org.oenexa.compliance.service.fake.FakeAmlRepositories.FakeAmlEventPublisher;
import org.oenexa.compliance.service.fake.FakeAmlRepositories.FakeAmlRuleConfigurationRepository;
import org.oenexa.compliance.service.fake.FakeAmlRepositories.FakeAmlTransactionSnapshotRepository;
import org.oenexa.compliance.service.fake.FakeAmlRepositories.FakeSuspiciousActivityReportRepository;
import org.oenexa.compliance.service.impl.AmlMonitoringServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AmlMonitoringServiceTest {

    private FakeAmlAlertRepository fakeAlertRepo;
    private FakeAmlTransactionSnapshotRepository fakeSnapshotRepo;
    private FakeSuspiciousActivityReportRepository fakeSarRepo;
    private FakeAmlRuleConfigurationRepository fakeRuleRepo;
    private FakeAmlEventPublisher fakePublisher;
    private AmlMonitoringService amlService;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        fakeAlertRepo = new FakeAmlAlertRepository();
        fakeSnapshotRepo = new FakeAmlTransactionSnapshotRepository();
        fakeSarRepo = new FakeSuspiciousActivityReportRepository();
        fakeRuleRepo = new FakeAmlRuleConfigurationRepository();
        fakePublisher = new FakeAmlEventPublisher();

        AmlPatternDetectionEngine engine = new AmlPatternDetectionEngine();
        FinCenSarGenerator generator = new FinCenSarGenerator();

        amlService = new AmlMonitoringServiceImpl(
                fakeAlertRepo,
                fakeSnapshotRepo,
                fakeSarRepo,
                fakeRuleRepo,
                engine,
                generator,
                fakePublisher
        );
    }

    @Test
    @DisplayName("Given direct sanction target, When evaluateTransaction is called, Then CRITICAL alert is saved and event published")
    void testEvaluateTransaction_SanctionTarget() {
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-1", "tx-1", new BigDecimal("100.00"), "USD", "USA", false, true
        );

        AmlAlertDto alert = amlService.evaluateTransaction(request);

        assertThat(alert.severity()).isEqualTo("CRITICAL");
        assertThat(alert.patternType()).isEqualTo(AmlPatternType.SANCTION_MATCH);
        assertThat(alert.status()).isEqualTo("OPEN");
        assertThat(alert.riskScore()).isEqualTo(1000);
        assertThat(alert.auditSignature()).isNotBlank();
        assertThat(fakePublisher.publishedAlerts).hasSize(1);
    }

    @Test
    @DisplayName("Given clean transaction, When evaluateTransaction is called, Then clean DTO returned without alert entity saved")
    void testEvaluateTransaction_Clean() {
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-clean", "tx-clean", new BigDecimal("500.00"), "USD", "USA", false, false
        );

        AmlAlertDto result = amlService.evaluateTransaction(request);

        assertThat(result.status()).isEqualTo("CLEAN");
        assertThat(result.severity()).isEqualTo("LOW");
        assertThat(result.riskScore()).isEqualTo(10);
        assertThat(result.auditSignature()).isNotBlank();
        assertThat(fakeAlertRepo.findAll()).isEmpty();
    }

    @Test
    @DisplayName("Given transaction ingest request, When ingestTransaction is called, Then snapshot is stored and evaluated")
    void testIngestTransaction() {
        AmlTransactionIngestRequest request = new AmlTransactionIngestRequest(
                "tx-ingest-1",
                "cust-ingest",
                "cp-1",
                "USA",
                new BigDecimal("9500.00"),
                "USD",
                "TRANSFER",
                LocalDateTime.now()
        );

        AmlAlertDto alert = amlService.ingestTransaction(request);

        assertThat(alert.patternType()).isEqualTo(AmlPatternType.STRUCTURING);
        assertThat(alert.severity()).isEqualTo("HIGH");
        assertThat(fakeSnapshotRepo.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("Given an open alert, When fileSarReport is called, Then SAR is filed and reference recorded")
    void testFileSarReport_Success() {
        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("AML-ALERT-1");
        alert.setCustomerId("cust-sar");
        alert.setPatternType(AmlPatternType.STRUCTURING);
        alert.setStatus("OPEN");
        alert.setNarrative("Potential structuring detected");
        fakeAlertRepo.save(alert);

        AmlAlertDto filed = amlService.fileSarReport("AML-ALERT-1", "Suspicious split deposits confirmed by analyst");

        assertThat(filed.sarFiled()).isTrue();
        assertThat(filed.status()).isEqualTo("REPORTED_SAR");
        assertThat(filed.sarReference()).startsWith("FINCEN-SAR-");
    }

    @Test
    @DisplayName("Given non-existent alert, When fileSarReport is called, Then ResourceNotFoundException is thrown")
    void testFileSarReport_NotFound() {
        assertThatThrownBy(() -> amlService.fileSarReport("NON_EXISTENT", "notes"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given official SAR filing request, When fileOfficialSar is called, Then SAR entity is saved and published")
    void testFileOfficialSar_Success() {
        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("AML-ALERT-OFFICIAL");
        alert.setCustomerId("cust-official");
        alert.setPatternType(AmlPatternType.SMURFING);
        alert.setAmount(new BigDecimal("12000.00"));
        alert.setCurrency("USD");
        alert.setStatus("OPEN");
        fakeAlertRepo.save(alert);

        SarFilingRequest request = new SarFilingRequest(
                "AML-ALERT-OFFICIAL",
                "FINCEN_US",
                "INITIAL",
                "Evil Corp Ltd",
                "EIN-991823",
                "Grand Cayman",
                "Multiple smurfing transactions exceeding threshold",
                "OFFICER-42",
                "Immediate regulatory disclosure"
        );

        SuspiciousActivityReportDto sarDto = amlService.fileOfficialSar(request);

        assertThat(sarDto.sarId()).startsWith("FINCEN-SAR-");
        assertThat(sarDto.status()).isEqualTo("SUBMITTED");
        assertThat(sarDto.rawFilingXml()).contains("<FinCEN_BSAR_111");
        assertThat(fakePublisher.publishedSars).hasSize(1);

        AmlAlertEntity updatedAlert = fakeAlertRepo.findByAlertId("AML-ALERT-OFFICIAL").orElseThrow();
        assertThat(updatedAlert.isSarFiled()).isTrue();
        assertThat(updatedAlert.getStatus()).isEqualTo("REPORTED_SAR");
    }

    @Test
    @DisplayName("Given non-existent alert, When fileOfficialSar is called, Then ResourceNotFoundException is thrown")
    void testFileOfficialSar_NotFound() {
        SarFilingRequest request = new SarFilingRequest(
                "NON-EXISTENT", "FINCEN_US", "INITIAL", "Subject", null, null, "Narrative", "OFF-1", null
        );
        assertThatThrownBy(() -> amlService.fileOfficialSar(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given valid disposition update, When updateDisposition is called, Then status and narrative are updated")
    void testUpdateDisposition_Success() {
        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("AML-DISPO-1");
        alert.setCustomerId("cust-dispo");
        alert.setPatternType(AmlPatternType.UNUSUAL_VOLUME);
        alert.setStatus("OPEN");
        alert.setNarrative("Initial alert");
        fakeAlertRepo.save(alert);

        AmlDispositionRequest request = new AmlDispositionRequest("DISMISSED_FALSE_POSITIVE", "OFF-99", "Legitimate business spike");

        AmlAlertDto updated = amlService.updateDisposition("AML-DISPO-1", request);

        assertThat(updated.status()).isEqualTo("DISMISSED_FALSE_POSITIVE");
        assertThat(updated.narrative()).contains("Legitimate business spike");
        assertThat(updated.auditSignature()).isNotBlank();
    }

    @Test
    @DisplayName("Given non-existent alert, When updateDisposition is called, Then ResourceNotFoundException is thrown")
    void testUpdateDisposition_NotFound() {
        AmlDispositionRequest request = new AmlDispositionRequest("DISMISSED", "OFF-99", "Notes");
        assertThatThrownBy(() -> amlService.updateDisposition("NON-EXISTENT", request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given filtering criteria, When getAlerts is called, Then matching alerts are returned")
    void testGetAlerts_Filters() {
        AmlAlertEntity a1 = new AmlAlertEntity();
        a1.setAlertId("A-1");
        a1.setCustomerId("C-1");
        a1.setStatus("OPEN");
        a1.setSeverity("HIGH");
        a1.setPatternType(AmlPatternType.STRUCTURING);
        fakeAlertRepo.save(a1);

        AmlAlertEntity a2 = new AmlAlertEntity();
        a2.setAlertId("A-2");
        a2.setCustomerId("C-2");
        a2.setStatus("CLOSED");
        a2.setSeverity("CRITICAL");
        a2.setPatternType(AmlPatternType.SANCTION_MATCH);
        fakeAlertRepo.save(a2);

        assertThat(amlService.getAlerts(null, null, "C-1")).hasSize(1);
        assertThat(amlService.getAlerts("CLOSED", null, null)).hasSize(1);
        assertThat(amlService.getAlerts(null, "CRITICAL", null)).hasSize(1);
        assertThat(amlService.getAlerts(null, null, null)).hasSize(2);
    }

    @Test
    @DisplayName("Given alertId, When getAlertById is called, Then alert is returned or exception thrown")
    void testGetAlertById() {
        AmlAlertEntity a1 = new AmlAlertEntity();
        a1.setAlertId("A-10");
        a1.setCustomerId("C-10");
        a1.setPatternType(AmlPatternType.PEP_MATCH);
        fakeAlertRepo.save(a1);

        assertThat(amlService.getAlertById("A-10").customerId()).isEqualTo("C-10");
        assertThatThrownBy(() -> amlService.getAlertById("UNKNOWN"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given customerId, When getAlertsByCustomer is called, Then list is returned")
    void testGetAlertsByCustomer() {
        AmlAlertEntity a1 = new AmlAlertEntity();
        a1.setAlertId("A-11");
        a1.setCustomerId("C-11");
        a1.setPatternType(AmlPatternType.SMURFING);
        fakeAlertRepo.save(a1);

        assertThat(amlService.getAlertsByCustomer("C-11")).hasSize(1);
    }

    @Test
    @DisplayName("Given filed SARs, When getAllSars, getSarById, and exportSarXml are called, Then results match")
    void testSarQueriesAndExport() {
        SuspiciousActivityReportEntity sar = new SuspiciousActivityReportEntity();
        sar.setSarId("SAR-TEST-1");
        sar.setAlertId("AML-1");
        sar.setCustomerId("CUST-1");
        sar.setSubjectName("Alice");
        sar.setSummaryNarrative("Structuring");
        sar.setRawFilingXml("<FinCEN_BSAR_111>test</FinCEN_BSAR_111>");
        sar.setOfficerId("OFF-1");
        fakeSarRepo.save(sar);

        assertThat(amlService.getAllSars()).hasSize(1);
        assertThat(amlService.getSarById("SAR-TEST-1").subjectName()).isEqualTo("Alice");
        assertThat(amlService.exportSarXml("SAR-TEST-1")).isEqualTo("<FinCEN_BSAR_111>test</FinCEN_BSAR_111>");

        assertThatThrownBy(() -> amlService.getSarById("UNKNOWN"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> amlService.exportSarXml("UNKNOWN"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given rules in repository or empty repository, When getActiveRules is called, Then rules are returned")
    void testGetActiveRules() {
        // When empty, returns default rules
        List<AmlRuleDto> defaultRules = amlService.getActiveRules();
        assertThat(defaultRules).isNotEmpty();

        // When custom rule added
        AmlRuleConfigurationEntity customRule = new AmlRuleConfigurationEntity();
        customRule.setRuleId("CUSTOM-1");
        customRule.setRuleName("Custom Structuring");
        customRule.setPatternType(AmlPatternType.STRUCTURING);
        customRule.setThresholdAmount(new BigDecimal("8000.00"));
        customRule.setWindowHours(48);
        customRule.setEnabled(true);
        customRule.setSeverity("HIGH");
        customRule.setDescription("Custom 48h structuring");
        fakeRuleRepo.save(customRule);

        List<AmlRuleDto> activeRules = amlService.getActiveRules();
        assertThat(activeRules).hasSize(1);
        assertThat(activeRules.get(0).ruleId()).isEqualTo("CUSTOM-1");
    }

    @Test
    @DisplayName("Given evaluateTransaction with null amount, currency, transactionType, and timestamp, When evaluated, Then defaults are applied")
    void testEvaluateTransaction_NullFields() {
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-nulls", "tx-nulls", null, null, null, false, false,
                null, null, null, null, null
        );
        AmlAlertDto alert = amlService.evaluateTransaction(request);
        assertThat(alert.status()).isEqualTo("CLEAN");
        assertThat(fakeSnapshotRepo.findAll()).isNotEmpty();
    }

    @Test
    @DisplayName("Given official SAR filing request with null jurisdiction and filing type, When fileOfficialSar is called, Then defaults are used")
    void testFileOfficialSar_Defaults() {
        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("AML-ALERT-DEFAULT");
        alert.setCustomerId("cust-default");
        alert.setPatternType(AmlPatternType.SMURFING);
        alert.setAmount(new BigDecimal("12000.00"));
        alert.setCurrency("USD");
        alert.setStatus("OPEN");
        fakeAlertRepo.save(alert);

        SarFilingRequest request = new SarFilingRequest(
                "AML-ALERT-DEFAULT",
                null,
                null,
                "Default Corp",
                "TAX-123",
                "123 Main St",
                "Default filing test",
                "OFFICER-1",
                null
        );

        SuspiciousActivityReportDto sar = amlService.fileOfficialSar(request);
        assertThat(sar.reportingJurisdiction()).isEqualTo("FINCEN_US");
        assertThat(sar.filingType()).isEqualTo("INITIAL");
    }
}
