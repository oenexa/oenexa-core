package org.oenexa.banking.repository;

import org.oenexa.banking.entity.TransferEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TransferRepository extends JpaRepository<TransferEntity, Long> {
    Optional<TransferEntity> findByReference(String reference);

    List<TransferEntity> findByUserId(Long userId);
}
