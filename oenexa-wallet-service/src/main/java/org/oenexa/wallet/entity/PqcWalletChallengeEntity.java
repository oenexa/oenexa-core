package org.oenexa.wallet.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Immutable challenge fields. Only the repository's conditional update may mark consumption. */
@Entity
@Table(name = "pqc_wallet_challenges")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class PqcWalletChallengeEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "challenge_id", nullable = false, unique = true, length = 64, updatable = false)
    private String challengeId;

    @Column(name = "user_id", nullable = false, length = 128, updatable = false)
    private String ownerUserId;

    @Column(name = "public_key_hex", nullable = false, columnDefinition = "TEXT", updatable = false)
    private String publicKeyHex;

    @Column(name = "canonical_address", nullable = false, length = 66, updatable = false)
    private String canonicalAddress;

    @Column(name = "algorithm", nullable = false, length = 32, updatable = false)
    private String algorithm;

    @Column(name = "binding_version", nullable = false, length = 16, updatable = false)
    private String bindingVersion;

    @Column(name = "nonce_hex", nullable = false, length = 64, updatable = false)
    private String nonceHex;

    @Column(name = "issued_at_ms", nullable = false, updatable = false)
    private long issuedAtMillis;

    @Column(name = "expires_at_ms", nullable = false, updatable = false)
    private long expiresAtMillis;

    @Column(name = "consumed_at_ms")
    private Long consumedAtMillis;
}
