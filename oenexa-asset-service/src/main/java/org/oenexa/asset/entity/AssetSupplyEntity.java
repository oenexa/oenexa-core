package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "asset_supply", indexes = {
    @Index(name = "idx_asset_supply_symbol", columnList = "symbol", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetSupplyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id")
    private Long assetId;

    @Column(nullable = false, unique = true, length = 20)
    private String symbol;

    @Column(name = "total_supply", precision = 36, scale = 4)
    private BigDecimal totalSupply;

    @Column(name = "circulating_supply", precision = 36, scale = 4)
    private BigDecimal circulatingSupply;

    @Column(name = "max_supply", precision = 36, scale = 4)
    private BigDecimal maxSupply;

    @Column(name = "burned_supply", precision = 36, scale = 4)
    private BigDecimal burnedSupply;

    @Column(name = "locked_supply", precision = 36, scale = 4)
    private BigDecimal lockedSupply;

    @Column(name = "treasury_supply", precision = 36, scale = 4)
    private BigDecimal treasurySupply;

    @UpdateTimestamp
    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;
}
