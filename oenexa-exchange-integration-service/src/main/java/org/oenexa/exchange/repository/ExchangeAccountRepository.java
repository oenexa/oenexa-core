package org.oenexa.exchange.repository;

import org.oenexa.exchange.entity.ExchangeAccountEntity;
import org.oenexa.exchange.entity.ExchangeAccountStatus;
import org.oenexa.exchange.entity.ExchangeId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExchangeAccountRepository extends JpaRepository<ExchangeAccountEntity, String> {
    Optional<ExchangeAccountEntity> findByExchangeId(ExchangeId exchangeId);
    List<ExchangeAccountEntity> findByStatus(ExchangeAccountStatus status);
}
