package org.oenexa.withdrawal.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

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

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getAsset() { return asset; }
    public void setAsset(String asset) { this.asset = asset; }

    public String getNetwork() { return network; }
    public void setNetwork(String network) { this.network = network; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
