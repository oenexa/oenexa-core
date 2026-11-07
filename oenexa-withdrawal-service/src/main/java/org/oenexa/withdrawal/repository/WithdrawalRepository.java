package org.oenexa.withdrawal.repository;

import org.oenexa.withdrawal.entity.WithdrawalEntity;
import org.oenexa.withdrawal.entity.WithdrawalStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WithdrawalRepository extends JpaRepository<WithdrawalEntity, String> {
    List<WithdrawalEntity> findByUserId(String userId);
    List<WithdrawalEntity> findByStatus(WithdrawalStatus status);
}
