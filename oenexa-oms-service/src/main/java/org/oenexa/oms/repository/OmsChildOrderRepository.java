package org.oenexa.oms.repository;

import org.oenexa.oms.entity.OmsChildOrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OmsChildOrderRepository extends JpaRepository<OmsChildOrderEntity, String> {
    List<OmsChildOrderEntity> findByParentOrderId(String parentOrderId);
}
