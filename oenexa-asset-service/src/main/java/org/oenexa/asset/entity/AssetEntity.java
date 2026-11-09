package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "assets", indexes = {
    @Index(name = "idx_asset_symbol", columnList = "symbol", unique = true),
    @Index(name = "idx_asset_slug", columnList = "slug"),
    @Index(name = "idx_asset_trading_status", columnList = "trading_status"),
    @Index(name = "idx_asset_category", columnList = "category")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String symbol;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 100)
    private String slug;

    @Column(length = 50)
    @Builder.Default
    private String category = "Layer 1";

    @Column(nullable = false)
    @Builder.Default
    private Integer decimals = 18;

    @Column(name = "icon_url", length = 512)
    private String iconUrl;

    @Column(name = "website_url", length = 255)
    private String websiteUrl;

    @Column(name = "whitepaper_url", length = 512)
    private String whitepaperUrl;

    @Column(name = "explorer_url", length = 512)
    private String explorerUrl;

    @Column(name = "project_status", length = 30)
    @Builder.Default
    private String projectStatus = "ACTIVE";

    @Column(name = "launch_date", length = 30)
    private String launchDate;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "coingecko_id", length = 50)
    private String coingeckoId;

    @Column(name = "coinmarketcap_id", length = 50)
    private String coinmarketcapId;

    @Enumerated(EnumType.STRING)
    @Column(name = "deposit_status", nullable = false, length = 20)
    @Builder.Default
    private AssetStatus depositStatus = AssetStatus.ENABLED;

    @Enumerated(EnumType.STRING)
    @Column(name = "withdrawal_status", nullable = false, length = 20)
    @Builder.Default
    private AssetStatus withdrawalStatus = AssetStatus.ENABLED;

    @Enumerated(EnumType.STRING)
    @Column(name = "trading_status", nullable = false, length = 20)
    @Builder.Default
    private AssetStatus tradingStatus = AssetStatus.ENABLED;

    @Column(name = "min_deposit", precision = 36, scale = 18, nullable = false)
    @Builder.Default
    private BigDecimal minDeposit = BigDecimal.ZERO;

    @Column(name = "min_withdrawal", precision = 36, scale = 18, nullable = false)
    @Builder.Default
    private BigDecimal minWithdrawal = BigDecimal.ZERO;

    @Column(name = "max_withdrawal_24h", precision = 36, scale = 18)
    private BigDecimal maxWithdrawal24h;

    @Column(name = "is_base_quote", nullable = false)
    @Builder.Default
    private Boolean isBaseQuote = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
