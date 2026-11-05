package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;
import org.oenexa.compliance.dto.EvidenceType;

@Entity
@Table(name = "case_evidence_attachments")
@Getter
@Setter
@NoArgsConstructor
public class EvidenceAttachmentEntity extends AuditableEntity {

    @Column(name = "attachment_id", nullable = false, unique = true)
    private String attachmentId;

    @Column(name = "case_id", nullable = false)
    private String caseId;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_type", nullable = false)
    private EvidenceType fileType;

    @Column(name = "file_hash_sha256", nullable = false, length = 64)
    private String fileHashSha256;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(name = "storage_uri", nullable = false, length = 512)
    private String storageUri;

    @Column(name = "uploader_officer_id", nullable = false, length = 64)
    private String uploaderOfficerId;

    @Column(name = "description", length = 1024)
    private String description;

    @Column(name = "audit_signature", length = 256)
    private String auditSignature;
}
