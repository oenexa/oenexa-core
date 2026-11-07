package org.oenexa.oms.repository;

import org.oenexa.oms.entity.OmsOrderEntity;
import org.oenexa.oms.entity.OmsOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OmsOrderRepository extends JpaRepository<OmsOrderEntity, String> {
    Optional<OmsOrderEntity> findByClientOrderId(String clientOrderId);
    List<OmsOrderEntity> findByUserId(String userId);
    List<OmsOrderEntity> findByUserIdAndStatus(String userId, OmsOrderStatus status);
    List<OmsOrderEntity> findBySymbolAndStatus(String symbol, OmsOrderStatus status);
}
