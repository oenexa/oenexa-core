package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "asset_contracts", indexes = {
    @Index(name = "idx_asset_contract_symbol", columnList = "symbol"),
    @Index(name = "idx_asset_contract_address", columnList = "contract_address"),
    @Index(name = "idx_asset_contract_network", columnList = "network_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetContractEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id")
    private Long assetId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(name = "network_id", nullable = false, length = 50)
    private String networkId; // ETHEREUM, BSC, TRON, SOLANA, POLYGON, ARBITRUM, OPTIMISM, BASE, AVALANCHE

    @Column(name = "contract_address", nullable = false, length = 255)
    private String contractAddress;

    @Column(name = "token_standard", nullable = false, length = 30)
    private String tokenStandard; // ERC20, TRC20, BEP20, SPL, NATIVE

    @Column(nullable = false)
    @Builder.Default
    private Integer decimals = 18;

    @Column(name = "is_verified", nullable = false)
    @Builder.Default
    private Boolean isVerified = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
}
