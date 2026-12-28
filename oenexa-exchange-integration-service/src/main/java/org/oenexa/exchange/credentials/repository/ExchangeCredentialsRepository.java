package org.oenexa.exchange.credentials.repository;

import org.oenexa.exchange.credentials.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsStatus;
import org.oenexa.exchange.common.model.ExchangeId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExchangeCredentialsRepository extends JpaRepository<ExchangeCredentialsEntity, String> {
    Optional<ExchangeCredentialsEntity> findByExchangeIdAndStatus(ExchangeId exchangeId, ExchangeCredentialsStatus status);
    List<ExchangeCredentialsEntity> findByExchangeId(ExchangeId exchangeId);
    List<ExchangeCredentialsEntity> findByStatus(ExchangeCredentialsStatus status);
}
