package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.TrustProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TrustProfileRepository extends JpaRepository<TrustProfileEntity, Long> {
    Optional<TrustProfileEntity> findByCustomerId(String customerId);
}
