package org.oenexa.compliance.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SuspiciousActivityReportDto(
    String sarId,
    String alertId,
    String customerId,
    String reportingJurisdiction,
    String filingType,
    String status,
    String subjectName,
    String subjectTaxId,
    String subjectAddress,
    BigDecimal totalSuspiciousAmount,
    String currency,
    String summaryNarrative,
    String rawFilingXml,
    String officerId,
    String officerNotes,
    String auditSignature,
    LocalDateTime filedAt
) {}
