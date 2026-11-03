package org.oenexa.securitysvc.repository;

import org.oenexa.securitysvc.entity.HmacNonceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface HmacNonceRepository extends JpaRepository<HmacNonceEntity, Long> {
    Optional<HmacNonceEntity> findByNonce(String nonce);
    boolean existsByNonce(String nonce);
}
