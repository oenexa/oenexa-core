package org.oenexa.compliance.dto;

import java.time.LocalDateTime;

public record EvidenceAttachmentDto(
        String attachmentId,
        String caseId,
        String fileName,
        EvidenceType fileType,
        String fileHashSha256,
        long fileSizeBytes,
        String storageUri,
        String uploaderOfficerId,
        String description,
        String auditSignature,
        LocalDateTime createdAt
) {}
