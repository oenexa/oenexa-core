package org.oenexa.withdrawal.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Setter
@Getter
@Entity
@Table(name = "withdrawal_whitelists", uniqueConstraints = {
    @UniqueConstraint(name = "uk_user_asset_addr", columnNames = {"user_id", "asset", "address"})
})
public class WithdrawalWhitelistEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId;

    @Column(name = "asset", length = 16, nullable = false)
    private String asset;

    @Column(name = "network", length = 32, nullable = false)
    private String network;

    @Column(name = "address", length = 128, nullable = false)
    private String address;

    @Column(name = "label", length = 64)
    private String label;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public WithdrawalWhitelistEntity() {}

    public WithdrawalWhitelistEntity(String userId, String asset, String network, String address, String label) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.asset = asset;
        this.network = network;
        this.address = address;
        this.label = label;
        this.isActive = true;
        this.createdAt = Instant.now();
    }

}
