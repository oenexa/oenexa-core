package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "asset_social_links", indexes = {
    @Index(name = "idx_social_symbol", columnList = "symbol"),
    @Index(name = "idx_social_platform", columnList = "platform")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetSocialLinkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id")
    private Long assetId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(nullable = false, length = 50)
    private String platform; // TWITTER, TELEGRAM, DISCORD, REDDIT, GITHUB

    @Column(nullable = false, length = 512)
    private String url;
}
