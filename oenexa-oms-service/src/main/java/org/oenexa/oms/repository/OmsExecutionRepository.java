package org.oenexa.oms.repository;

import org.oenexa.oms.entity.OmsExecutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OmsExecutionRepository extends JpaRepository<OmsExecutionEntity, String> {
    List<OmsExecutionEntity> findByParentOrderId(String parentOrderId);
}
