package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "blockchain_networks", indexes = {
    @Index(name = "idx_network_id", columnList = "network_id", unique = true),
    @Index(name = "idx_network_type", columnList = "blockchain_type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockchainNetworkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "network_id", nullable = false, unique = true, length = 50)
    private String networkId; // BITCOIN, ETHEREUM, SOLANA, BSC, TRON, POLYGON, AVALANCHE, ARBITRUM, OPTIMISM, BASE, OENEXA

    @Column(name = "network_name", nullable = false, length = 100)
    private String networkName; // e.g. "Bitcoin Mainnet", "Ethereum Mainnet", "Base"

    @Column(name = "blockchain_type", nullable = false, length = 30)
    private String blockchainType; // UTXO, EVM, SVM, TVM, PQC_L1

    @Column(name = "native_asset", nullable = false, length = 20)
    private String nativeAsset; // BTC, ETH, SOL, BNB, TRX, POL, AVAX, ARB, OP, ETH, ONXC

    @Column(name = "rpc_endpoint", length = 512)
    private String rpcEndpoint;

    @Column(name = "explorer_url", length = 512)
    private String explorerUrl;

    @Column(name = "chain_id")
    private Long chainId;

    @Column(name = "confirmation_count", nullable = false)
    @Builder.Default
    private Integer confirmationCount = 12;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
}
