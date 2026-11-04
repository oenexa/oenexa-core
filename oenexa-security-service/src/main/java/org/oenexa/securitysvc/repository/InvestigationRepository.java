package org.oenexa.securitysvc.repository;

import org.oenexa.securitysvc.entity.InvestigationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InvestigationRepository extends JpaRepository<InvestigationEntity, Long> {
}
