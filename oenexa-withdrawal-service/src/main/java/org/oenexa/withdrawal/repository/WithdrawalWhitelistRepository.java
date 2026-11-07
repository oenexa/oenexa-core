package org.oenexa.withdrawal.repository;

import org.oenexa.withdrawal.entity.WithdrawalWhitelistEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WithdrawalWhitelistRepository extends JpaRepository<WithdrawalWhitelistEntity, String> {
    List<WithdrawalWhitelistEntity> findByUserId(String userId);
    Optional<WithdrawalWhitelistEntity> findByUserIdAndAssetAndAddressAndIsActiveTrue(String userId, String asset, String address);
}
