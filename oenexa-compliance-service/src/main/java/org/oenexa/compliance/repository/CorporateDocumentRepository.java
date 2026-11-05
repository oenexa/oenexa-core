package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.CorporateDocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CorporateDocumentRepository extends JpaRepository<CorporateDocumentEntity, Long> {
    Optional<CorporateDocumentEntity> findByDocumentId(String documentId);
    List<CorporateDocumentEntity> findByBusinessId(String businessId);
}
