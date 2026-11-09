package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "asset_exchange_listings", indexes = {
    @Index(name = "idx_listing_symbol", columnList = "symbol"),
    @Index(name = "idx_listing_exchange", columnList = "exchange_name")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetExchangeListingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id")
    private Long assetId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(name = "exchange_name", nullable = false, length = 50)
    private String exchangeName; // BINANCE, COINBASE, KRAKEN, OKX, BYBIT, OENEXA

    @Column(name = "trading_pair", nullable = false, length = 30)
    private String tradingPair; // e.g. BTCUSDT, BTCUSD, ETHUSDT

    @Column(name = "listing_date", length = 30)
    private String listingDate;

    @Column(name = "liquidity_score", precision = 8, scale = 2)
    private BigDecimal liquidityScore;

    @Column(name = "volume_score", precision = 8, scale = 2)
    private BigDecimal volumeScore;

    @Column(length = 20)
    @Builder.Default
    private String status = "ACTIVE";

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
