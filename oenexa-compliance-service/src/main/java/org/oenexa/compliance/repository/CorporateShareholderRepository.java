package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.CorporateShareholderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CorporateShareholderRepository extends JpaRepository<CorporateShareholderEntity, Long> {
    Optional<CorporateShareholderEntity> findByShareholderId(String shareholderId);
    List<CorporateShareholderEntity> findByBusinessId(String businessId);
    List<CorporateShareholderEntity> findByOwnerEntityId(String ownerEntityId);
}
