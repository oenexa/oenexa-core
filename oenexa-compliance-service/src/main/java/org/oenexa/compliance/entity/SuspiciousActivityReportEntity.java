package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "suspicious_activity_reports")
public class SuspiciousActivityReportEntity extends AuditableEntity {

    @Column(name = "sar_id", nullable = false, unique = true)
    private String sarId;

    @Column(name = "alert_id", nullable = false)
    private String alertId;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(name = "reporting_jurisdiction", length = 32, nullable = false)
    private String reportingJurisdiction = "FINCEN_US"; // FINCEN_US, EU_FIU, UK_FCA, FATF_GLOBAL

    @Column(name = "filing_type", length = 32, nullable = false)
    private String filingType = "INITIAL"; // INITIAL, CORRECTED, SUPPLEMENTAL

    @Column(name = "status", length = 32, nullable = false)
    private String status = "DRAFTED"; // DRAFTED, SUBMITTED, ACKNOWLEDGED, CLOSED

    @Column(name = "subject_name", nullable = false)
    private String subjectName;

    @Column(name = "subject_tax_id", length = 64)
    private String subjectTaxId;

    @Column(name = "subject_address", length = 512)
    private String subjectAddress;

    @Column(name = "total_suspicious_amount", precision = 24, scale = 8)
    private BigDecimal totalSuspiciousAmount;

    @Column(name = "currency", length = 12)
    private String currency;

    @Column(name = "summary_narrative", length = 4096, nullable = false)
    private String summaryNarrative;

    @Lob
    @Column(name = "raw_filing_xml", columnDefinition = "TEXT")
    private String rawFilingXml;

    @Column(name = "officer_id", nullable = false)
    private String officerId;

    @Column(name = "officer_notes", length = 2048)
    private String officerNotes;

    @Column(name = "audit_signature", length = 256)
    private String auditSignature;

    public SuspiciousActivityReportEntity() {
        super();
        setCreatedAt(LocalDateTime.now());
        setUpdatedAt(LocalDateTime.now());
    }

    public String getSarId() { return sarId; }
    public void setSarId(String sarId) { this.sarId = sarId; }

    public String getAlertId() { return alertId; }
    public void setAlertId(String alertId) { this.alertId = alertId; }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public String getReportingJurisdiction() { return reportingJurisdiction; }
    public void setReportingJurisdiction(String reportingJurisdiction) { this.reportingJurisdiction = reportingJurisdiction; }

    public String getFilingType() { return filingType; }
    public void setFilingType(String filingType) { this.filingType = filingType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }

    public String getSubjectTaxId() { return subjectTaxId; }
    public void setSubjectTaxId(String subjectTaxId) { this.subjectTaxId = subjectTaxId; }

    public String getSubjectAddress() { return subjectAddress; }
    public void setSubjectAddress(String subjectAddress) { this.subjectAddress = subjectAddress; }

    public BigDecimal getTotalSuspiciousAmount() { return totalSuspiciousAmount; }
    public void setTotalSuspiciousAmount(BigDecimal totalSuspiciousAmount) { this.totalSuspiciousAmount = totalSuspiciousAmount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getSummaryNarrative() { return summaryNarrative; }
    public void setSummaryNarrative(String summaryNarrative) { this.summaryNarrative = summaryNarrative; }

    public String getRawFilingXml() { return rawFilingXml; }
    public void setRawFilingXml(String rawFilingXml) { this.rawFilingXml = rawFilingXml; }

    public String getOfficerId() { return officerId; }
    public void setOfficerId(String officerId) { this.officerId = officerId; }

    public String getOfficerNotes() { return officerNotes; }
    public void setOfficerNotes(String officerNotes) { this.officerNotes = officerNotes; }

    public String getAuditSignature() { return auditSignature; }
    public void setAuditSignature(String auditSignature) { this.auditSignature = auditSignature; }
}
