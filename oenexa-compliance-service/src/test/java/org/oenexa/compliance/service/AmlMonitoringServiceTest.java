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
import org.oenexa.compliance.kafka.AmlEventPublisher;
import org.oenexa.compliance.repository.AmlAlertRepository;
import org.oenexa.compliance.repository.AmlRuleConfigurationRepository;
import org.oenexa.compliance.repository.AmlTransactionSnapshotRepository;
import org.oenexa.compliance.repository.SuspiciousActivityReportRepository;
import org.oenexa.compliance.service.impl.AmlMonitoringServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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

    // Zero-Mock In-Memory Fake Repositories
    public static class FakeAmlAlertRepository implements AmlAlertRepository {
        private final Map<String, AmlAlertEntity> storage = new HashMap<>();

        @Override public Optional<AmlAlertEntity> findByAlertId(String alertId) { return Optional.ofNullable(storage.get(alertId)); }
        @Override public List<AmlAlertEntity> findByCustomerId(String customerId) { return storage.values().stream().filter(a -> customerId.equals(a.getCustomerId())).toList(); }
        @Override public List<AmlAlertEntity> findByStatus(String status) { return storage.values().stream().filter(a -> status.equals(a.getStatus())).toList(); }
        @Override public List<AmlAlertEntity> findBySeverity(String severity) { return storage.values().stream().filter(a -> severity.equals(a.getSeverity())).toList(); }
        @Override public List<AmlAlertEntity> findByPatternType(AmlPatternType patternType) { return storage.values().stream().filter(a -> patternType == a.getPatternType()).toList(); }
        @Override public List<AmlAlertEntity> findByCustomerIdAndStatus(String customerId, String status) { return storage.values().stream().filter(a -> customerId.equals(a.getCustomerId()) && status.equals(a.getStatus())).toList(); }

        @Override
        public <S extends AmlAlertEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            storage.put(entity.getAlertId(), entity);
            return entity;
        }

        @Override public Optional<AmlAlertEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<AmlAlertEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<AmlAlertEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(AmlAlertEntity entity) { storage.remove(entity.getAlertId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends AmlAlertEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends AmlAlertEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends AmlAlertEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<AmlAlertEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public AmlAlertEntity getOne(Long id) { return null; }
        @Override public AmlAlertEntity getById(Long id) { return null; }
        @Override public AmlAlertEntity getReferenceById(Long id) { return null; }
        @Override public <S extends AmlAlertEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends AmlAlertEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends AmlAlertEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends AmlAlertEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends AmlAlertEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends AmlAlertEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends AmlAlertEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends AmlAlertEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<AmlAlertEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<AmlAlertEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    public static class FakeAmlTransactionSnapshotRepository implements AmlTransactionSnapshotRepository {
        private final Map<String, AmlTransactionSnapshotEntity> storage = new HashMap<>();

        @Override public Optional<AmlTransactionSnapshotEntity> findByTransactionId(String transactionId) { return storage.values().stream().filter(s -> transactionId.equals(s.getTransactionId())).findFirst(); }
        @Override public List<AmlTransactionSnapshotEntity> findByCustomerId(String customerId) { return storage.values().stream().filter(s -> customerId.equals(s.getCustomerId())).toList(); }
        @Override public List<AmlTransactionSnapshotEntity> findByCustomerIdAndTransactionTimestampAfter(String customerId, LocalDateTime timestamp) {
            return storage.values().stream().filter(s -> customerId.equals(s.getCustomerId()) && s.getTransactionTimestamp().isAfter(timestamp)).toList();
        }
        @Override public List<AmlTransactionSnapshotEntity> findByCounterpartyId(String counterpartyId) { return storage.values().stream().filter(s -> counterpartyId.equals(s.getCounterpartyId())).toList(); }

        @Override
        public <S extends AmlTransactionSnapshotEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            storage.put(entity.getSnapshotId(), entity);
            return entity;
        }

        @Override public Optional<AmlTransactionSnapshotEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<AmlTransactionSnapshotEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<AmlTransactionSnapshotEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(AmlTransactionSnapshotEntity entity) { storage.remove(entity.getSnapshotId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends AmlTransactionSnapshotEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends AmlTransactionSnapshotEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends AmlTransactionSnapshotEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<AmlTransactionSnapshotEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public AmlTransactionSnapshotEntity getOne(Long id) { return null; }
        @Override public AmlTransactionSnapshotEntity getById(Long id) { return null; }
        @Override public AmlTransactionSnapshotEntity getReferenceById(Long id) { return null; }
        @Override public <S extends AmlTransactionSnapshotEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends AmlTransactionSnapshotEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends AmlTransactionSnapshotEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends AmlTransactionSnapshotEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends AmlTransactionSnapshotEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends AmlTransactionSnapshotEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends AmlTransactionSnapshotEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends AmlTransactionSnapshotEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<AmlTransactionSnapshotEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<AmlTransactionSnapshotEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    public static class FakeSuspiciousActivityReportRepository implements SuspiciousActivityReportRepository {
        private final Map<String, SuspiciousActivityReportEntity> storage = new HashMap<>();

        @Override public Optional<SuspiciousActivityReportEntity> findBySarId(String sarId) { return Optional.ofNullable(storage.get(sarId)); }
        @Override public Optional<SuspiciousActivityReportEntity> findByAlertId(String alertId) { return storage.values().stream().filter(s -> alertId.equals(s.getAlertId())).findFirst(); }
        @Override public List<SuspiciousActivityReportEntity> findByCustomerId(String customerId) { return storage.values().stream().filter(s -> customerId.equals(s.getCustomerId())).toList(); }
        @Override public List<SuspiciousActivityReportEntity> findByStatus(String status) { return storage.values().stream().filter(s -> status.equals(s.getStatus())).toList(); }

        @Override
        public <S extends SuspiciousActivityReportEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            storage.put(entity.getSarId(), entity);
            return entity;
        }

        @Override public Optional<SuspiciousActivityReportEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<SuspiciousActivityReportEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<SuspiciousActivityReportEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(SuspiciousActivityReportEntity entity) { storage.remove(entity.getSarId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends SuspiciousActivityReportEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends SuspiciousActivityReportEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends SuspiciousActivityReportEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<SuspiciousActivityReportEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public SuspiciousActivityReportEntity getOne(Long id) { return null; }
        @Override public SuspiciousActivityReportEntity getById(Long id) { return null; }
        @Override public SuspiciousActivityReportEntity getReferenceById(Long id) { return null; }
        @Override public <S extends SuspiciousActivityReportEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends SuspiciousActivityReportEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends SuspiciousActivityReportEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends SuspiciousActivityReportEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends SuspiciousActivityReportEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends SuspiciousActivityReportEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends SuspiciousActivityReportEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends SuspiciousActivityReportEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<SuspiciousActivityReportEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<SuspiciousActivityReportEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    public static class FakeAmlRuleConfigurationRepository implements AmlRuleConfigurationRepository {
        private final Map<String, AmlRuleConfigurationEntity> storage = new HashMap<>();

        @Override public Optional<AmlRuleConfigurationEntity> findByRuleId(String ruleId) { return Optional.ofNullable(storage.get(ruleId)); }
        @Override public List<AmlRuleConfigurationEntity> findByPatternType(AmlPatternType patternType) { return storage.values().stream().filter(r -> patternType == r.getPatternType()).toList(); }
        @Override public List<AmlRuleConfigurationEntity> findByEnabledTrue() { return storage.values().stream().filter(AmlRuleConfigurationEntity::isEnabled).toList(); }

        @Override
        public <S extends AmlRuleConfigurationEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            storage.put(entity.getRuleId(), entity);
            return entity;
        }

        @Override public Optional<AmlRuleConfigurationEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<AmlRuleConfigurationEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<AmlRuleConfigurationEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(AmlRuleConfigurationEntity entity) { storage.remove(entity.getRuleId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends AmlRuleConfigurationEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends AmlRuleConfigurationEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends AmlRuleConfigurationEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<AmlRuleConfigurationEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public AmlRuleConfigurationEntity getOne(Long id) { return null; }
        @Override public AmlRuleConfigurationEntity getById(Long id) { return null; }
        @Override public AmlRuleConfigurationEntity getReferenceById(Long id) { return null; }
        @Override public <S extends AmlRuleConfigurationEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends AmlRuleConfigurationEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends AmlRuleConfigurationEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends AmlRuleConfigurationEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends AmlRuleConfigurationEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends AmlRuleConfigurationEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends AmlRuleConfigurationEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends AmlRuleConfigurationEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<AmlRuleConfigurationEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<AmlRuleConfigurationEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    public static class FakeAmlEventPublisher implements AmlEventPublisher {
        public final List<PlatformEvent> publishedAlerts = new ArrayList<>();
        public final List<PlatformEvent> publishedSars = new ArrayList<>();

        @Override
        public void publishAlertCreated(PlatformEvent event) {
            publishedAlerts.add(event);
        }

        @Override
        public void publishSarFiled(PlatformEvent event) {
            publishedSars.add(event);
        }
    }
}
