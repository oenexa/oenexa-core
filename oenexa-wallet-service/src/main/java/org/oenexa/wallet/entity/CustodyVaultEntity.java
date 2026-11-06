package org.oenexa.wallet.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "custody_vaults")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustodyVaultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "vault_type", nullable = false, length = 30)
    private VaultType vaultType;

    @Column(name = "currency", nullable = false, length = 20)
    private String currency;

    @Column(name = "blockchain", nullable = false, length = 50)
    private String blockchain;

    @Column(name = "address", nullable = false, length = 255)
    private String address;

    @Column(name = "address_tag", length = 100)
    private String addressTag;

    @Builder.Default
    @Column(name = "balance", nullable = false, precision = 36, scale = 18)
    private BigDecimal balance = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "target_ratio", nullable = false, precision = 8, scale = 4)
    private BigDecimal targetRatio = new BigDecimal("0.0500");

    @Enumerated(EnumType.STRING)
    @Column(name = "security_type", nullable = false, length = 50)
    private VaultSecurityType securityType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private VaultStatus status;

    @Column(name = "last_sweep_at")
    private LocalDateTime lastSweepAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum VaultType {
        USER_WALLET,
        DEPOSIT_WALLET,
        COLLECTION_WALLET,
        HOT,
        WARM,
        COLD
    }

    public enum VaultSecurityType {
        MPC_2OF3,
        MULTISIG_3OF5,
        HARDWARE_HSM,
        VAULT_ENCRYPTED
    }

    public enum VaultStatus {
        ACTIVE,
        REBALANCING,
        MAINTENANCE,
        FROZEN
    }
}
