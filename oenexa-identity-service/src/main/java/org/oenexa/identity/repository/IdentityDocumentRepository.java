package org.oenexa.identity.repository;

import org.oenexa.identity.entity.IdentityDocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IdentityDocumentRepository extends JpaRepository<IdentityDocumentEntity, Long> {
    Optional<IdentityDocumentEntity> findByDocumentId(String documentId);
    List<IdentityDocumentEntity> findByCustomerId(String customerId);
    List<IdentityDocumentEntity> findByIdentityId(String identityId);
    Optional<IdentityDocumentEntity> findByDocumentNumberAndIssuingCountry(String documentNumber, String issuingCountry);
    boolean existsByDocumentNumberAndIssuingCountry(String documentNumber, String issuingCountry);
}
