package org.oenexa.identity.repository;

import org.oenexa.identity.entity.BiometricVerificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BiometricVerificationRepository extends JpaRepository<BiometricVerificationEntity, Long> {
    Optional<BiometricVerificationEntity> findByVerificationId(String verificationId);
    List<BiometricVerificationEntity> findByCustomerId(String customerId);
}
