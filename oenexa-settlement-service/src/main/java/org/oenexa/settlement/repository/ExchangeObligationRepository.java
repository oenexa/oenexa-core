package org.oenexa.settlement.repository;

import org.oenexa.settlement.entity.ExchangeObligationEntity;
import org.oenexa.settlement.entity.ObligationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExchangeObligationRepository extends JpaRepository<ExchangeObligationEntity, String> {
    Optional<ExchangeObligationEntity> findByExchangeIdAndCurrency(String exchangeId, String currency);
    List<ExchangeObligationEntity> findByExchangeId(String exchangeId);
    List<ExchangeObligationEntity> findByStatus(ObligationStatus status);
}
