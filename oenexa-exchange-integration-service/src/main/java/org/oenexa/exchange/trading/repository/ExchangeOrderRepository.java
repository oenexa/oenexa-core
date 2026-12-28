package org.oenexa.exchange.trading.repository;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.trading.entity.ExchangeOrderEntity;
import org.oenexa.exchange.trading.entity.ExchangeOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExchangeOrderRepository extends JpaRepository<ExchangeOrderEntity, String> {
    Optional<ExchangeOrderEntity> findByClientOrderId(String clientOrderId);
    Optional<ExchangeOrderEntity> findByExchangeIdAndExchangeOrderId(ExchangeId exchangeId, String exchangeOrderId);
    List<ExchangeOrderEntity> findByExchangeId(ExchangeId exchangeId);
    List<ExchangeOrderEntity> findBySymbolAndStatus(String symbol, ExchangeOrderStatus status);
}
