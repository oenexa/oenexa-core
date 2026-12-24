package org.oenexa.wallet.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Persisted post-quantum ML-DSA-65 proof-of-possession binding linking a user to a canonical ONXC native address.
 */
@Entity
@Table(name = "pqc_wallet_bindings")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PqcWalletBindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, length = 128)
    private String userId;

    @Column(name = "canonical_address", nullable = false, unique = true, length = 66)
    private String canonicalAddress;

    @Column(name = "public_key_hex", nullable = false, columnDefinition = "TEXT")
    private String publicKeyHex;

    @Column(name = "public_key_fingerprint", nullable = false, length = 64)
    private String publicKeyFingerprint;

    @Column(name = "algorithm", nullable = false, length = 32)
    private String algorithm;

    @Column(name = "binding_version", nullable = false, length = 16)
    private String bindingVersion;

    @Column(name = "challenge_id", nullable = false, unique = true, length = 64)
    private String challengeId;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "verified_at", nullable = false)
    private Instant verifiedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
