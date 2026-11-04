package org.oenexa.identity.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.constant.IdentityType;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDate;

@Entity
@Table(name = "identity_documents", indexes = {
        @Index(name = "idx_doc_id", columnList = "document_id", unique = true),
        @Index(name = "idx_doc_customer", columnList = "customer_id"),
        @Index(name = "idx_doc_num_country", columnList = "document_number,issuing_country")
})
@Getter
@Setter
@NoArgsConstructor
public class IdentityDocumentEntity extends AuditableEntity {

    @Column(name = "document_id", nullable = false, unique = true, length = 64)
    private String documentId;

    @Column(name = "identity_id", length = 64)
    private String identityId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 32)
    private IdentityType documentType;

    @Column(name = "document_number", nullable = false, length = 64)
    private String documentNumber;

    @Column(name = "issuing_country", nullable = false, length = 8)
    private String issuingCountry;

    @Column(name = "issue_date")
    private LocalDate issueDate;

    @Column(name = "expiration_date", nullable = false)
    private LocalDate expirationDate;

    @Column(name = "document_status", nullable = false, length = 32)
    private String documentStatus = "PENDING";

    @Column(name = "storage_reference", length = 256)
    private String storageReference;

    // OCR extracted data
    @Column(name = "extracted_name", length = 192)
    private String extractedName;

    @Column(name = "extracted_dob")
    private LocalDate extractedDob;

    @Column(name = "extracted_document_number", length = 64)
    private String extractedDocumentNumber;

    @Column(name = "extracted_nationality", length = 8)
    private String extractedNationality;

    @Column(name = "extracted_country", length = 8)
    private String extractedCountry;

    @Column(name = "extracted_issue_date")
    private LocalDate extractedIssueDate;

    @Column(name = "extracted_expiry_date")
    private LocalDate extractedExpiryDate;

    @Column(name = "mrz_data", length = 256)
    private String mrzData;

    @Column(name = "ocr_confidence", nullable = false)
    private int ocrConfidence = 0;

    @Column(name = "checksum_valid", nullable = false)
    private boolean checksumValid = false;

    @Column(name = "forgery_detected", nullable = false)
    private boolean forgeryDetected = false;

    @Column(name = "manipulation_detected", nullable = false)
    private boolean manipulationDetected = false;

    @Column(name = "image_quality_score", nullable = false)
    private int imageQualityScore = 0;
}
