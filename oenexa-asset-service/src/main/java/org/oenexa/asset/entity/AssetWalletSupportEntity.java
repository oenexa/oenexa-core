package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "asset_wallet_support", indexes = {
    @Index(name = "idx_wallet_support_symbol", columnList = "symbol"),
    @Index(name = "idx_wallet_support_network", columnList = "network_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetWalletSupportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id")
    private Long assetId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(name = "network_id", nullable = false, length = 50)
    private String networkId; // BITCOIN, ETHEREUM, SOLANA, BSC, TRON, POLYGON, ARBITRUM, OPTIMISM, BASE, AVALANCHE, OENEXA

    @Column(name = "deposit_enabled", nullable = false)
    @Builder.Default
    private Boolean depositEnabled = true;

    @Column(name = "withdrawal_enabled", nullable = false)
    @Builder.Default
    private Boolean withdrawalEnabled = true;

    @Column(name = "trading_enabled", nullable = false)
    @Builder.Default
    private Boolean tradingEnabled = true;

    @Column(name = "memo_required", nullable = false)
    @Builder.Default
    private Boolean memoRequired = false;

    @Column(name = "min_confirmations", nullable = false)
    @Builder.Default
    private Integer minConfirmations = 12;

    @Column(name = "withdrawal_fee", precision = 36, scale = 18)
    @Builder.Default
    private BigDecimal withdrawalFee = BigDecimal.ZERO;
}
