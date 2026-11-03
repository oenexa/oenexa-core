package org.oenexa.securitysvc.repository;

import org.oenexa.securitysvc.entity.SecretKeyEntity;
import org.oenexa.securitysvc.entity.SecretStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SecretKeyRepository extends JpaRepository<SecretKeyEntity, Long> {
    Optional<SecretKeyEntity> findByKeyNameAndStatus(String keyName, SecretStatus status);
    List<SecretKeyEntity> findByKeyNameOrderByKeyVersionDesc(String keyName);
    Optional<SecretKeyEntity> findByKeyNameAndKeyVersion(String keyName, Integer keyVersion);
}
