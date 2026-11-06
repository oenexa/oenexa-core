package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "asset_networks", indexes = {
    @Index(name = "idx_asset_network_asset_id", columnList = "asset_id"),
    @Index(name = "idx_asset_network_blockchain", columnList = "blockchain"),
    @Index(name = "uk_asset_network_chain", columnList = "asset_id, blockchain", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetNetworkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id", nullable = false)
    private Long assetId;

    @Column(nullable = false, length = 50)
    private String blockchain;

    @Column(name = "network_name", nullable = false, length = 100)
    private String networkName;

    @Column(name = "contract_address", length = 255)
    private String contractAddress;

    @Column(nullable = false)
    private Integer decimals;

    @Enumerated(EnumType.STRING)
    @Column(name = "deposit_status", nullable = false, length = 20)
    @Builder.Default
    private AssetStatus depositStatus = AssetStatus.ENABLED;

    @Enumerated(EnumType.STRING)
    @Column(name = "withdrawal_status", nullable = false, length = 20)
    @Builder.Default
    private AssetStatus withdrawalStatus = AssetStatus.ENABLED;

    @Column(name = "min_deposit", precision = 36, scale = 18, nullable = false)
    @Builder.Default
    private BigDecimal minDeposit = BigDecimal.ZERO;

    @Column(name = "min_withdrawal", precision = 36, scale = 18, nullable = false)
    @Builder.Default
    private BigDecimal minWithdrawal = BigDecimal.ZERO;

    @Column(name = "withdrawal_fee", precision = 36, scale = 18, nullable = false)
    @Builder.Default
    private BigDecimal withdrawalFee = BigDecimal.ZERO;

    @Column(name = "confirmation_count", nullable = false)
    @Builder.Default
    private Integer confirmationCount = 12;

    @Column(name = "memo_required", nullable = false)
    @Builder.Default
    private Boolean memoRequired = false;

    @Column(name = "gas_limit")
    @Builder.Default
    private Long gasLimit = 21000L;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
