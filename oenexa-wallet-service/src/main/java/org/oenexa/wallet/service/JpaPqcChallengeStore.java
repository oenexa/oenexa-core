package org.oenexa.wallet.service;

import org.oenexa.security.pqc.PqcWalletBindingChallengeService;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService.ChallengeStore;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService.WalletBindingChallenge;
import org.oenexa.wallet.entity.PqcWalletChallengeEntity;
import org.oenexa.wallet.repository.PqcWalletChallengeRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Shares single-use challenges across wallet replicas, retaining consumed rows for audit. */
@Component
public class JpaPqcChallengeStore implements ChallengeStore {
    private final PqcWalletChallengeRepository repository;

    public JpaPqcChallengeStore(PqcWalletChallengeRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void put(WalletBindingChallenge challenge) {
        repository.save(PqcWalletChallengeEntity.builder()
                .challengeId(challenge.challengeId())
                .ownerUserId(challenge.ownerUserId())
                .publicKeyHex(challenge.publicKeyHex())
                .canonicalAddress(challenge.canonicalAddress())
                .algorithm(challenge.algorithm())
                .bindingVersion(challenge.bindingVersion())
                .nonceHex(challenge.nonceHex())
                .issuedAtMillis(challenge.issuedAt().toEpochMilli())
                .expiresAtMillis(challenge.expiresAt().toEpochMilli())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public WalletBindingChallenge find(String challengeId) {
        return repository.findByChallengeId(challengeId).map(JpaPqcChallengeStore::restore).orElse(null);
    }

    private static WalletBindingChallenge restore(PqcWalletChallengeEntity entity) {
        Instant expiresAt = Instant.ofEpochMilli(entity.getExpiresAtMillis());
        String message = PqcWalletBindingChallengeService.messageFor(entity.getOwnerUserId(),
                entity.getCanonicalAddress(), entity.getNonceHex(), expiresAt);
        return new WalletBindingChallenge(entity.getChallengeId(), entity.getOwnerUserId(), entity.getPublicKeyHex(),
                entity.getCanonicalAddress(), entity.getAlgorithm(), entity.getBindingVersion(), entity.getNonceHex(),
                message, Instant.ofEpochMilli(entity.getIssuedAtMillis()), expiresAt);
    }

    /** Commit before proof validation so failure or rollback cannot make a challenge reusable. */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean consume(String challengeId, Instant now) {
        return repository.consume(challengeId, now.toEpochMilli()) == 1;
    }
}
