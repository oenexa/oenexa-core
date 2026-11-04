package org.oenexa.kyc.repository;

import org.oenexa.kyc.entity.VerificationHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationHistoryRepository extends JpaRepository<VerificationHistoryEntity, Long> {
    List<VerificationHistoryEntity> findByUserId(Long userId);
}
