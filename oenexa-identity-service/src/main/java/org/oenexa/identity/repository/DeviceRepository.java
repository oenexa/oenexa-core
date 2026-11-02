package org.oenexa.identity.repository;

import org.oenexa.identity.entity.DeviceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DeviceRepository extends JpaRepository<DeviceEntity, Long> {
    Optional<DeviceEntity> findByUserIdAndFingerprint(Long userId, String fingerprint);
}
