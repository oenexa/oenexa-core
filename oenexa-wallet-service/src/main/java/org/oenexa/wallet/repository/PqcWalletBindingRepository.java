package org.oenexa.wallet.repository;

import org.oenexa.wallet.entity.PqcWalletBindingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PqcWalletBindingRepository extends JpaRepository<PqcWalletBindingEntity, Long> {
    Optional<PqcWalletBindingEntity> findByCanonicalAddressAndStatus(String canonicalAddress, String status);
    List<PqcWalletBindingEntity> findByUserIdOrderByVerifiedAtDesc(String userId);
    boolean existsByCanonicalAddress(String canonicalAddress);
}
