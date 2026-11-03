package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "kyc_documents")
@Getter
@Setter
public class DocumentEntity extends AuditableEntity {

    @Column(nullable = false)
    private Long kycProfileId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DocumentType documentType;

    @Column(nullable = false)
    private String documentUrl;

    public DocumentEntity() {
        super();
    }

    public LocalDateTime getUploadedAt() {
        return getCreatedAt();
    }

    public void setUploadedAt(LocalDateTime uploadedAt) {
        setCreatedAt(uploadedAt);
    }
}
