package org.oenexa.identity.repository;

import org.oenexa.identity.entity.IdentityEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IdentityRepository extends JpaRepository<IdentityEntity, Long> {
    Optional<IdentityEntity> findByIdentityId(String identityId);
    List<IdentityEntity> findByCustomerId(String customerId);
    Optional<IdentityEntity> findByIdentityNumberAndCountryCode(String identityNumber, String countryCode);
    boolean existsByIdentityNumberAndCountryCode(String identityNumber, String countryCode);
}
