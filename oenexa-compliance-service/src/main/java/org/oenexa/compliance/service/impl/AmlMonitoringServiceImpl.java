package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.AmlAlertDto;
import org.oenexa.compliance.dto.AmlEvaluationRequest;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.repository.AmlAlertRepository;
import org.oenexa.compliance.service.AmlMonitoringService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AmlMonitoringServiceImpl implements AmlMonitoringService {

    private static final BigDecimal STRUCTURING_LOWER = new BigDecimal("9000.00");
    private static final BigDecimal STRUCTURING_UPPER = new BigDecimal("10000.00");
    private static final Set<String> SANCTIONED_JURISDICTIONS = Set.of("PRK", "IRN", "SYR", "CUB", "RUS");

    private final AmlAlertRepository amlAlertRepository;

    @Override
    @Transactional
    public AmlAlertDto evaluateTransaction(AmlEvaluationRequest request) {
        AmlPatternType detectedPattern = null;
        String severity = "LOW";
        String narrative = "Standard transaction screened cleanly.";

        if (request.isSanctionTarget()) {
            detectedPattern = AmlPatternType.SANCTION_MATCH;
            severity = "CRITICAL";
            narrative = "Direct hit against OFAC/UN/EU sanctions designated person/entity watchlist.";
        } else if (request.counterpartyJurisdiction() != null && SANCTIONED_JURISDICTIONS.contains(request.counterpartyJurisdiction().toUpperCase())) {
            detectedPattern = AmlPatternType.SANCTION_MATCH;
            severity = "CRITICAL";
            narrative = "Counterparty originating or terminating in high-risk sanctioned jurisdiction: " + request.counterpartyJurisdiction();
        } else if (request.isPepExposed()) {
            detectedPattern = AmlPatternType.PEP_MATCH;
            severity = "HIGH";
            narrative = "Transaction involves Politically Exposed Person (PEP) subject to enhanced due diligence.";
        } else if (isStructuring(request.amount())) {
            detectedPattern = AmlPatternType.STRUCTURING;
            severity = "HIGH";
            narrative = String.format("Potential Structuring detected: Amount %s is immediately below the $10,000 threshold.", request.amount());
        }

        if (detectedPattern == null) {
            // No alert triggered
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
                    "Transaction within standard compliance bounds",
                    LocalDateTime.now()
            );
        }

        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("AML-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        alert.setCustomerId(request.customerId());
        alert.setPatternType(detectedPattern);
        alert.setAmount(request.amount());
        alert.setCurrency(request.currency());
        alert.setTransactionId(request.transactionId());
        alert.setSeverity(severity);
        alert.setStatus("OPEN");
        alert.setSarFiled(false);
        alert.setNarrative(narrative);

        AmlAlertEntity saved = amlAlertRepository.save(alert);
        return mapToDto(saved);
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
    @Transactional(readOnly = true)
    public List<AmlAlertDto> getAlertsByCustomer(String customerId) {
        return amlAlertRepository.findByCustomerId(customerId).stream()
                .map(this::mapToDto)
                .toList();
    }

    private boolean isStructuring(BigDecimal amount) {
        if (amount == null) return false;
        return amount.compareTo(STRUCTURING_LOWER) >= 0 && amount.compareTo(STRUCTURING_UPPER) < 0;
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
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now()
        );
    }
}
