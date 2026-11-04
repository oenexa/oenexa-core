package org.oenexa.reporting.repository;

import org.oenexa.reporting.entity.InstitutionalAuditExportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InstitutionalAuditExportRepository extends JpaRepository<InstitutionalAuditExportEntity, Long> {
    Optional<InstitutionalAuditExportEntity> findByExportId(String exportId);
    List<InstitutionalAuditExportEntity> findByInstitutionName(String institutionName);
}
