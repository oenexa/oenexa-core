package org.oenexa.withdrawal.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "withdrawals", indexes = {
    @Index(name = "idx_with_user", columnList = "user_id"),
    @Index(name = "idx_with_status", columnList = "status")
})
public class WithdrawalEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId;

    @Column(name = "asset", length = 16, nullable = false)
    private String asset;

    @Column(name = "network", length = 32, nullable = false)
    private String network;

    @Column(name = "destination_address", length = 128, nullable = false)
    private String destinationAddress;

    @Column(name = "amount", precision = 24, scale = 8, nullable = false)
    private BigDecimal amount;

    @Column(name = "fee", precision = 24, scale = 8, nullable = false)
    private BigDecimal fee;

    @Column(name = "net_amount", precision = 24, scale = 8, nullable = false)
    private BigDecimal netAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private WithdrawalStatus status = WithdrawalStatus.REQUESTED;

    @Column(name = "risk_score", nullable = false)
    private int riskScore = 0;

    @Column(name = "requires_admin_approval", nullable = false)
    private Boolean requiresAdminApproval = false;

    @Column(name = "admin_approved_by", length = 64)
    private String adminApprovedBy;

    @Column(name = "rejection_reason", length = 255)
    private String rejectionReason;

    @Column(name = "tx_hash", length = 128)
    private String txHash;

    @Column(name = "confirmations", nullable = false)
    private int confirmations = 0;

    @Column(name = "required_confirmations", nullable = false)
    private int requiredConfirmations = 1;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        updatedAt = Instant.now();
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }

    public WithdrawalEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getAsset() { return asset; }
    public void setAsset(String asset) { this.asset = asset; }

    public String getNetwork() { return network; }
    public void setNetwork(String network) { this.network = network; }

    public String getDestinationAddress() { return destinationAddress; }
    public void setDestinationAddress(String destinationAddress) { this.destinationAddress = destinationAddress; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public BigDecimal getFee() { return fee; }
    public void setFee(BigDecimal fee) { this.fee = fee; }

    public BigDecimal getNetAmount() { return netAmount; }
    public void setNetAmount(BigDecimal netAmount) { this.netAmount = netAmount; }

    public WithdrawalStatus getStatus() { return status; }
    public void setStatus(WithdrawalStatus status) { this.status = status; }

    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }

    public Boolean getRequiresAdminApproval() { return requiresAdminApproval; }
    public void setRequiresAdminApproval(Boolean requiresAdminApproval) { this.requiresAdminApproval = requiresAdminApproval; }

    public String getAdminApprovedBy() { return adminApprovedBy; }
    public void setAdminApprovedBy(String adminApprovedBy) { this.adminApprovedBy = adminApprovedBy; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public String getTxHash() { return txHash; }
    public void setTxHash(String txHash) { this.txHash = txHash; }

    public int getConfirmations() { return confirmations; }
    public void setConfirmations(int confirmations) { this.confirmations = confirmations; }

    public int getRequiredConfirmations() { return requiredConfirmations; }
    public void setRequiredConfirmations(int requiredConfirmations) { this.requiredConfirmations = requiredConfirmations; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
