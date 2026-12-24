package org.oenexa.wallet.repository;

import org.oenexa.wallet.entity.PqcWalletChallengeEntity;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PqcWalletChallengeRepository extends Repository<PqcWalletChallengeEntity, Long> {
    PqcWalletChallengeEntity save(PqcWalletChallengeEntity challenge);

    Optional<PqcWalletChallengeEntity> findByChallengeId(String challengeId);

    @Modifying
    @Query("""
            update PqcWalletChallengeEntity c set c.consumedAtMillis = :now
            where c.challengeId = :id and c.consumedAtMillis is null
            and c.issuedAtMillis <= :now and c.expiresAtMillis > :now
            """)
    int consume(@Param("id") String challengeId, @Param("now") long nowMillis);
}
