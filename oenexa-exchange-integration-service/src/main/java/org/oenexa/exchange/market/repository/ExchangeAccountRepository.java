package org.oenexa.exchange.market.repository;

import org.oenexa.exchange.market.entity.ExchangeAccountEntity;
import org.oenexa.exchange.market.entity.ExchangeAccountStatus;
import org.oenexa.exchange.common.model.ExchangeId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExchangeAccountRepository extends JpaRepository<ExchangeAccountEntity, String> {
    Optional<ExchangeAccountEntity> findByExchangeId(ExchangeId exchangeId);
    List<ExchangeAccountEntity> findByStatus(ExchangeAccountStatus status);
}
