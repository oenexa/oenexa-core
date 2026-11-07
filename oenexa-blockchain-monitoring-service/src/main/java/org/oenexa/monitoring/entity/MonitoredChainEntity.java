package org.oenexa.monitoring.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "monitored_chains")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MonitoredChainEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String blockchain;

    @Enumerated(EnumType.STRING)
    @Column(name = "chain_type", nullable = false, length = 30)
    private ChainType chainType;

    @Column(name = "network_name", nullable = false, length = 100)
    private String networkName;

    @Column(name = "rpc_url", length = 255)
    private String rpcUrl;

    @Column(name = "last_scanned_block", nullable = false)
    @Builder.Default
    private Long lastScannedBlock = 0L;

    @Column(name = "confirmation_threshold", nullable = false)
    @Builder.Default
    private Integer confirmationThreshold = 12;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "scan_interval_ms", nullable = false)
    @Builder.Default
    private Long scanIntervalMs = 5000L;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
