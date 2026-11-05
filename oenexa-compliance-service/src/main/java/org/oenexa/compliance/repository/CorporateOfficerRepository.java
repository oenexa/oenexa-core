package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.CorporateOfficerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CorporateOfficerRepository extends JpaRepository<CorporateOfficerEntity, Long> {
    Optional<CorporateOfficerEntity> findByOfficerId(String officerId);
    List<CorporateOfficerEntity> findByBusinessId(String businessId);
}
