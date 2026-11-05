package org.oenexa.kyc.repository;

import org.oenexa.kyc.entity.SourceOfWealthEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SourceOfWealthRepository extends JpaRepository<SourceOfWealthEntity, Long> {
    List<SourceOfWealthEntity> findByCustomerId(UUID customerId);
}
