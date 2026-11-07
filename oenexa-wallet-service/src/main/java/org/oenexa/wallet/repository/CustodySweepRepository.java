package org.oenexa.wallet.repository;

import org.oenexa.wallet.entity.CustodySweepEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustodySweepRepository extends JpaRepository<CustodySweepEntity, Long> {
    Optional<CustodySweepEntity> findBySweepUuid(String sweepUuid);
    List<CustodySweepEntity> findByCurrency(String currency);
    List<CustodySweepEntity> findByStatus(CustodySweepEntity.SweepStatus status);
}
