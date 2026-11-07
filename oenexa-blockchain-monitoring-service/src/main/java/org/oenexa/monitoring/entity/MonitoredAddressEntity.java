package org.oenexa.monitoring.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "monitored_addresses", indexes = {
    @Index(name = "idx_user_addresses", columnList = "user_id"),
    @Index(name = "idx_lookup_addr", columnList = "blockchain, address")
}, uniqueConstraints = {
    @UniqueConstraint(name = "uk_chain_address", columnNames = {"blockchain", "address"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MonitoredAddressEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "wallet_id")
    private Long walletId;

    @Column(nullable = false, length = 50)
    private String blockchain;

    @Column(nullable = false, length = 20)
    private String currency;

    @Column(nullable = false, length = 255)
    private String address;

    @Column(name = "memo_tag", length = 50)
    private String memoTag;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
}
