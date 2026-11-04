package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.CorporateKybEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CorporateKybRepository extends JpaRepository<CorporateKybEntity, Long> {
    Optional<CorporateKybEntity> findByBusinessId(String businessId);
}
