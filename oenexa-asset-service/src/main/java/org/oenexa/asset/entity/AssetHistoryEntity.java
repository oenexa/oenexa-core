package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "asset_history", indexes = {
    @Index(name = "idx_history_symbol", columnList = "symbol"),
    @Index(name = "idx_history_action", columnList = "action")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id")
    private Long assetId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(nullable = false, length = 50)
    private String action; // DISCOVERED, CREATED, METADATA_UPDATED, CONTRACT_ADDED, STATUS_CHANGED, LISTED, DELISTED

    @Column(columnDefinition = "TEXT")
    private String details;

    @Column(name = "performed_by", length = 100)
    @Builder.Default
    private String performedBy = "SYSTEM_SYNC";

    @CreationTimestamp
    @Column(name = "timestamp", updatable = false)
    private Instant timestamp;
}
