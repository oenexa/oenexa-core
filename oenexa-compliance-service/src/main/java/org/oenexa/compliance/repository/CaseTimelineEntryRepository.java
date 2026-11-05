package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.CaseTimelineEntryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CaseTimelineEntryRepository extends JpaRepository<CaseTimelineEntryEntity, Long> {
    Optional<CaseTimelineEntryEntity> findByTimelineId(String timelineId);
    List<CaseTimelineEntryEntity> findByCaseIdOrderByCreatedAtAsc(String caseId);
    long countByCaseId(String caseId);
}
