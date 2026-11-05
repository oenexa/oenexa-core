package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.common.util.AuditSignatureUtils;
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
import org.oenexa.compliance.service.AmlMonitoringService;
import org.oenexa.compliance.service.AmlPatternDetectionEngine;
import org.oenexa.compliance.service.FinCenSarGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AmlMonitoringServiceImpl implements AmlMonitoringService {

    private final AmlAlertRepository amlAlertRepository;
    private final AmlTransactionSnapshotRepository snapshotRepository;
    private final SuspiciousActivityReportRepository sarRepository;
    private final AmlRuleConfigurationRepository ruleRepository;
    private final AmlPatternDetectionEngine patternDetectionEngine;
    private final FinCenSarGenerator finCenSarGenerator;
    private final AmlEventPublisher eventPublisher;

    @Override
    @Transactional
    public AmlAlertDto evaluateTransaction(AmlEvaluationRequest request) {
        List<AmlTransactionSnapshotEntity> history = snapshotRepository.findByCustomerId(request.customerId());

        // Snapshot this transaction for rolling-window monitoring
        AmlTransactionSnapshotEntity snapshot = new AmlTransactionSnapshotEntity();
        snapshot.setSnapshotId("SNAP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        snapshot.setTransactionId(request.transactionId());
        snapshot.setCustomerId(request.customerId());
        snapshot.setCounterpartyId(request.counterpartyId());
        snapshot.setCounterpartyJurisdiction(request.counterpartyJurisdiction());
        snapshot.setAmount(request.amount() != null ? request.amount() : BigDecimal.ZERO);
        snapshot.setCurrency(request.currency() != null ? request.currency() : "USD");
        snapshot.setTransactionType(request.transactionType() != null ? request.transactionType() : "TRANSFER");
        snapshot.setTransactionTimestamp(request.timestamp() != null ? request.timestamp() : LocalDateTime.now());
        snapshotRepository.save(snapshot);

        AmlPatternDetectionEngine.DetectionResult result = patternDetectionEngine.evaluate(request, history);

        if (!result.detected()) {
            return new AmlAlertDto(
                    "NO_ALERT_" + UUID.randomUUID(),
                    request.customerId(),
                    AmlPatternType.UNUSUAL_VOLUME,
                    request.amount(),
                    request.currency(),
                    request.transactionId(),
                    "LOW",
                    "CLEAN",
                    false,
                    null,
                    result.narrative(),
                    LocalDateTime.now(),
                    request.counterpartyId(),
                    request.counterpartyJurisdiction(),
                    result.riskScore(),
                    AuditSignatureUtils.generateSignature("CLEAN:" + request.transactionId())
            );
        }

        String alertId = "AML-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String auditPayload = String.format("AML:%s:CUST=%s:PATTERN=%s:AMT=%s:SCORE=%d",
                alertId, request.customerId(), result.patternType().name(), request.amount(), result.riskScore());
        String signature = AuditSignatureUtils.generateSignature(auditPayload);

        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId(alertId);
        alert.setCustomerId(request.customerId());
        alert.setPatternType(result.patternType());
        alert.setAmount(request.amount());
        alert.setCurrency(request.currency());
        alert.setTransactionId(request.transactionId());
        alert.setCounterpartyId(request.counterpartyId());
        alert.setCounterpartyJurisdiction(request.counterpartyJurisdiction());
        alert.setSeverity(result.severity());
        alert.setStatus("OPEN");
        alert.setSarFiled(false);
        alert.setRiskScore(result.riskScore());
        alert.setAuditSignature(signature);
        alert.setNarrative(result.narrative());

        AmlAlertEntity saved = amlAlertRepository.save(alert);
        AmlAlertDto dto = mapToDto(saved);

        eventPublisher.publishAlertCreated(PlatformEvent.create(
                "compliance-service", request.customerId(), alertId, "aml.alert.created", dto
        ));

        return dto;
    }

    @Override
    @Transactional
    public AmlAlertDto ingestTransaction(AmlTransactionIngestRequest request) {
        AmlEvaluationRequest evalRequest = new AmlEvaluationRequest(
                request.customerId(),
                request.transactionId(),
                request.amount(),
                request.currency(),
                request.counterpartyJurisdiction(),
                false,
                false,
                request.counterpartyId(),
                request.transactionType(),
                null,
                null,
                request.timestamp()
        );
        return evaluateTransaction(evalRequest);
    }

    @Override
    @Transactional
    public AmlAlertDto fileSarReport(String alertId, String officerNotes) {
        AmlAlertEntity alert = amlAlertRepository.findByAlertId(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("AML Alert not found with id: " + alertId));

        alert.setSarFiled(true);
        alert.setStatus("REPORTED_SAR");
        alert.setSarReference("FINCEN-SAR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        alert.setNarrative(alert.getNarrative() + " | Officer Notes: " + officerNotes);

        AmlAlertEntity updated = amlAlertRepository.save(alert);
        return mapToDto(updated);
    }

    @Override
    @Transactional
    public SuspiciousActivityReportDto fileOfficialSar(SarFilingRequest request) {
        AmlAlertEntity alert = amlAlertRepository.findByAlertId(request.alertId())
                .orElseThrow(() -> new ResourceNotFoundException("AML Alert not found with id: " + request.alertId()));

        String filingRef = "FINCEN-SAR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        FinCenSarGenerator.SarFilingPayload payload = finCenSarGenerator.generateFinCenSarXml(request, alert, filingRef);

        SuspiciousActivityReportEntity sar = new SuspiciousActivityReportEntity();
        sar.setSarId(filingRef);
        sar.setAlertId(alert.getAlertId());
        sar.setCustomerId(alert.getCustomerId());
        sar.setReportingJurisdiction(request.reportingJurisdiction() != null ? request.reportingJurisdiction() : "FINCEN_US");
        sar.setFilingType(request.filingType() != null ? request.filingType() : "INITIAL");
        sar.setStatus("SUBMITTED");
        sar.setSubjectName(request.subjectName());
        sar.setSubjectTaxId(request.subjectTaxId());
        sar.setSubjectAddress(request.subjectAddress());
        sar.setTotalSuspiciousAmount(alert.getAmount());
        sar.setCurrency(alert.getCurrency());
        sar.setSummaryNarrative(request.summaryNarrative());
        sar.setRawFilingXml(payload.xmlContent());
        sar.setOfficerId(request.officerId());
        sar.setOfficerNotes(request.officerNotes());
        sar.setAuditSignature(payload.auditSignature());

        SuspiciousActivityReportEntity savedSar = sarRepository.save(sar);

        alert.setSarFiled(true);
        alert.setStatus("REPORTED_SAR");
        alert.setSarReference(filingRef);
        amlAlertRepository.save(alert);

        SuspiciousActivityReportDto dto = mapToSarDto(savedSar);
        eventPublisher.publishSarFiled(PlatformEvent.create(
                "compliance-service", alert.getCustomerId(), filingRef, "compliance.sar.filed", dto
        ));

        return dto;
    }

    @Override
    @Transactional
    public AmlAlertDto updateDisposition(String alertId, AmlDispositionRequest request) {
        AmlAlertEntity alert = amlAlertRepository.findByAlertId(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("AML Alert not found with id: " + alertId));

        alert.setStatus(request.disposition());
        alert.setNarrative(alert.getNarrative() + " | Disposition by " + request.officerId() + ": " + request.officerNotes());
        String newSignature = AuditSignatureUtils.generateSignature(
                "DISPOSITION:" + alertId + ":STATUS=" + request.disposition() + ":OFFICER=" + request.officerId()
        );
        alert.setAuditSignature(newSignature);

        AmlAlertEntity updated = amlAlertRepository.save(alert);
        return mapToDto(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AmlAlertDto> getAlerts(String status, String severity, String customerId) {
        List<AmlAlertEntity> entities;
        if (customerId != null) {
            entities = amlAlertRepository.findByCustomerId(customerId);
        } else if (status != null) {
            entities = amlAlertRepository.findByStatus(status);
        } else if (severity != null) {
            entities = amlAlertRepository.findBySeverity(severity);
        } else {
            entities = amlAlertRepository.findAll();
        }
        return entities.stream().map(this::mapToDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AmlAlertDto getAlertById(String alertId) {
        AmlAlertEntity entity = amlAlertRepository.findByAlertId(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("AML Alert not found with id: " + alertId));
        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AmlAlertDto> getAlertsByCustomer(String customerId) {
        return amlAlertRepository.findByCustomerId(customerId).stream()
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SuspiciousActivityReportDto> getAllSars() {
        return sarRepository.findAll().stream()
                .map(this::mapToSarDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SuspiciousActivityReportDto getSarById(String sarId) {
        SuspiciousActivityReportEntity entity = sarRepository.findBySarId(sarId)
                .orElseThrow(() -> new ResourceNotFoundException("SAR Report not found with id: " + sarId));
        return mapToSarDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public String exportSarXml(String sarId) {
        SuspiciousActivityReportEntity entity = sarRepository.findBySarId(sarId)
                .orElseThrow(() -> new ResourceNotFoundException("SAR Report not found with id: " + sarId));
        return entity.getRawFilingXml();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AmlRuleDto> getActiveRules() {
        List<AmlRuleConfigurationEntity> list = ruleRepository.findByEnabledTrue();
        if (list.isEmpty()) {
            return getDefaultRules();
        }
        return list.stream().map(r -> new AmlRuleDto(
                r.getRuleId(), r.getRuleName(), r.getPatternType(), r.getThresholdAmount(),
                r.getWindowHours(), r.isEnabled(), r.getSeverity(), r.getDescription()
        )).toList();
    }

    private List<AmlRuleDto> getDefaultRules() {
        return List.of(
                new AmlRuleDto("RULE-01", "Single-Transaction Structuring", AmlPatternType.STRUCTURING,
                        new BigDecimal("9000.00"), 24, true, "HIGH", "Flags single transactions in $9000-$9999 range"),
                new AmlRuleDto("RULE-02", "Multi-Transaction Smurfing", AmlPatternType.SMURFING,
                        new BigDecimal("10000.00"), 72, true, "HIGH", "Flags 72h cumulative sums >= $10,000 from small deposits"),
                new AmlRuleDto("RULE-03", "Layering Rapid Outflow", AmlPatternType.LAYERING,
                        new BigDecimal("0.80"), 1, true, "HIGH", "Flags outbound transfer >=80% within 30m of deposit"),
                new AmlRuleDto("RULE-04", "Sanctions Direct Match", AmlPatternType.SANCTION_MATCH,
                        BigDecimal.ZERO, 0, true, "CRITICAL", "Immediate block and critical alert on OFAC/UN match"),
                new AmlRuleDto("RULE-05", "PEP Exposure", AmlPatternType.PEP_MATCH,
                        BigDecimal.ZERO, 0, true, "HIGH", "Enhanced due diligence alert on PEP transaction")
        );
    }

    private AmlAlertDto mapToDto(AmlAlertEntity entity) {
        return new AmlAlertDto(
                entity.getAlertId(),
                entity.getCustomerId(),
                entity.getPatternType(),
                entity.getAmount(),
                entity.getCurrency(),
                entity.getTransactionId(),
                entity.getSeverity(),
                entity.getStatus(),
                entity.isSarFiled(),
                entity.getSarReference(),
                entity.getNarrative(),
                entity.getCreatedAt(),
                entity.getCounterpartyId(),
                entity.getCounterpartyJurisdiction(),
                entity.getRiskScore(),
                entity.getAuditSignature()
        );
    }

    private SuspiciousActivityReportDto mapToSarDto(SuspiciousActivityReportEntity entity) {
        return new SuspiciousActivityReportDto(
                entity.getSarId(),
                entity.getAlertId(),
                entity.getCustomerId(),
                entity.getReportingJurisdiction(),
                entity.getFilingType(),
                entity.getStatus(),
                entity.getSubjectName(),
                entity.getSubjectTaxId(),
                entity.getSubjectAddress(),
                entity.getTotalSuspiciousAmount(),
                entity.getCurrency(),
                entity.getSummaryNarrative(),
                entity.getRawFilingXml(),
                entity.getOfficerId(),
                entity.getOfficerNotes(),
                entity.getAuditSignature(),
                entity.getCreatedAt()
        );
    }
}
