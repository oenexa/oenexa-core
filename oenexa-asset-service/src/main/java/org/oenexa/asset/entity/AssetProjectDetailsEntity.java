package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "asset_project_details", indexes = {
    @Index(name = "idx_project_details_symbol", columnList = "symbol", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetProjectDetailsEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id")
    private Long assetId;

    @Column(nullable = false, unique = true, length = 20)
    private String symbol;

    @Column(name = "whitepaper_url", length = 512)
    private String whitepaperUrl;

    @Column(name = "explorer_url", length = 512)
    private String explorerUrl;

    @Column(name = "github_url", length = 512)
    private String githubUrl;

    @Column(name = "consensus_mechanism", length = 50)
    private String consensusMechanism; // PoW, PoS, DPoS, PoH, PQC-L1

    @Column(name = "hashing_algorithm", length = 50)
    private String hashingAlgorithm; // SHA-256, Ethash, Blake3, ML-KEM-1024
}
