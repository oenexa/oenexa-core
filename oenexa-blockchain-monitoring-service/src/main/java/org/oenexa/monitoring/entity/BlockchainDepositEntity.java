package org.oenexa.monitoring.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "blockchain_deposits", indexes = {
    @Index(name = "idx_deposit_user", columnList = "user_id"),
    @Index(name = "idx_deposit_status", columnList = "status"),
    @Index(name = "idx_deposit_tx", columnList = "tx_hash")
}, uniqueConstraints = {
    @UniqueConstraint(name = "uk_deposit_tx_chain", columnNames = {"tx_hash", "blockchain", "destination_address"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockchainDepositEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deposit_id", nullable = false, unique = true, length = 64)
    private String depositId;

    @Column(name = "tx_hash", nullable = false, length = 128)
    private String txHash;

    @Column(nullable = false, length = 50)
    private String blockchain;

    @Column(nullable = false, length = 20)
    private String currency;

    @Column(precision = 36, scale = 18, nullable = false)
    private BigDecimal amount;

    @Column(name = "sender_address", length = 255)
    private String senderAddress;

    @Column(name = "destination_address", nullable = false, length = 255)
    private String destinationAddress;

    @Column(name = "memo_tag", length = 50)
    private String memoTag;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "wallet_id")
    private Long walletId;

    @Column(name = "block_number", nullable = false)
    private Long blockNumber;

    @Column(name = "block_hash", length = 128)
    private String blockHash;

    @Column(name = "confirmation_count", nullable = false)
    @Builder.Default
    private Integer confirmationCount = 1;

    @Column(name = "required_confirmations", nullable = false)
    @Builder.Default
    private Integer requiredConfirmations = 12;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private DepositStatus status = DepositStatus.DETECTED;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "ledger_reference_id", length = 64)
    private String ledgerReferenceId;

    @CreationTimestamp
    @Column(name = "detected_at", updatable = false)
    private Instant detectedAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "credited_at")
    private Instant creditedAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
