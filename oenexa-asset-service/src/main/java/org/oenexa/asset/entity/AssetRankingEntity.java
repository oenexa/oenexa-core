package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "asset_rankings", indexes = {
    @Index(name = "idx_ranking_symbol", columnList = "symbol"),
    @Index(name = "idx_ranking_type_pos", columnList = "rank_type, rank_position")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetRankingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id")
    private Long assetId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(name = "rank_type", nullable = false, length = 50)
    private String rankType; // MARKET_CAP, VOLUME_24H, LIQUIDITY, SOCIAL_SCORE

    @Column(name = "rank_position", nullable = false)
    private Integer rankPosition;

    @Column(precision = 18, scale = 4)
    private BigDecimal score;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
