package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "asset_tags", indexes = {
    @Index(name = "idx_tag_symbol", columnList = "symbol"),
    @Index(name = "idx_tag_name", columnList = "tag_name")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetTagEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id")
    private Long assetId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(name = "tag_name", nullable = false, length = 50)
    private String tagName; // Layer 1, DeFi, AI, Stablecoin, Privacy, RWA

    @Column(length = 50)
    private String category;
}
