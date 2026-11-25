package org.oenexa.payment.repository;

import org.oenexa.payment.entity.PaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<PaymentEntity, Long> {
    Optional<PaymentEntity> findByUuid(String uuid);
    List<PaymentEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<PaymentEntity> findByProviderReference(String providerReference);
}
