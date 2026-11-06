package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.EvidenceAttachmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EvidenceAttachmentRepository extends JpaRepository<EvidenceAttachmentEntity, Long> {
    Optional<EvidenceAttachmentEntity> findByAttachmentId(String attachmentId);
    List<EvidenceAttachmentEntity> findByCaseId(String caseId);
    long countByCaseId(String caseId);
}
