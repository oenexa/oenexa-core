package org.oenexa.compliance.repository;

import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceCaseRepository extends JpaRepository<ComplianceCaseEntity, Long> {
    Optional<ComplianceCaseEntity> findByCaseId(String caseId);
    List<ComplianceCaseEntity> findByCustomerId(String customerId);
    List<ComplianceCaseEntity> findByStatus(ComplianceCaseStatus status);
}
