package org.oenexa.settlement.repository;

import org.oenexa.settlement.entity.SettlementStatus;
import org.oenexa.settlement.entity.TradeSettlementEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TradeSettlementRepository extends JpaRepository<TradeSettlementEntity, String> {
    Optional<TradeSettlementEntity> findByTradeId(String tradeId);
    List<TradeSettlementEntity> findByBuyerUserIdOrSellerUserId(String buyerUserId, String sellerUserId);
    List<TradeSettlementEntity> findByOrderId(String orderId);
    List<TradeSettlementEntity> findByStatus(SettlementStatus status);
}
