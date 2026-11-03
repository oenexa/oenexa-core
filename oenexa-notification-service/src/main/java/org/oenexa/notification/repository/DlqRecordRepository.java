package org.oenexa.notification.repository;

import org.oenexa.notification.entity.DlqRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DlqRecordRepository extends JpaRepository<DlqRecordEntity, Long> {
    Optional<DlqRecordEntity> findByDlqId(String dlqId);
    List<DlqRecordEntity> findByResolvedFalse();
}
