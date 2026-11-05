package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "corporate_documents")
public class CorporateDocumentEntity extends AuditableEntity {

    @Column(name = "document_id", nullable = false, unique = true)
    private String documentId;

    @Column(name = "business_id", nullable = false)
    private String businessId;

    @Column(name = "document_type", nullable = false, length = 64)
    private String documentType; // CERTIFICATE_OF_INCORPORATION, ARTICLES_OF_ASSOCIATION, BOARD_RESOLUTION, SHARE_REGISTER, PROOF_OF_BUSINESS_ADDRESS

    @Column(name = "document_reference", nullable = false, length = 256)
    private String documentReference;

    @Column(name = "file_name", length = 256)
    private String fileName;

    @Column(name = "issuing_authority", length = 128)
    private String issuingAuthority;

    @Column(name = "issuing_country", length = 10)
    private String issuingCountry;

    @Column(name = "issue_date", length = 32)
    private String issueDate;

    @Column(name = "expiry_date", length = 32)
    private String expiryDate;

    @Column(name = "verification_status", length = 32)
    private String verificationStatus = "PENDING_REVIEW"; // VERIFIED, REJECTED, PENDING_REVIEW

    @Column(name = "rejection_reason", length = 512)
    private String rejectionReason;

    public CorporateDocumentEntity() {
        super();
        setCreatedAt(LocalDateTime.now());
        setUpdatedAt(LocalDateTime.now());
    }

    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public String getBusinessId() { return businessId; }
    public void setBusinessId(String businessId) { this.businessId = businessId; }

    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }

    public String getDocumentReference() { return documentReference; }
    public void setDocumentReference(String documentReference) { this.documentReference = documentReference; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getIssuingAuthority() { return issuingAuthority; }
    public void setIssuingAuthority(String issuingAuthority) { this.issuingAuthority = issuingAuthority; }

    public String getIssuingCountry() { return issuingCountry; }
    public void setIssuingCountry(String issuingCountry) { this.issuingCountry = issuingCountry; }

    public String getIssueDate() { return issueDate; }
    public void setIssueDate(String issueDate) { this.issueDate = issueDate; }

    public String getExpiryDate() { return expiryDate; }
    public void setExpiryDate(String expiryDate) { this.expiryDate = expiryDate; }

    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
}
