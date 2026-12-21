package org.oenexa.wallet.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.oenexa.wallet.util.AddressFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Database-backed registry of supported tokens/coins, their blockchain networks,
 * address encoding format, memo/tag requirements, and deposit/withdrawal policies.
 */
@Entity
@Table(
        name = "supported_asset_networks",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_asset_currency_blockchain",
                columnNames = {"currency_code", "blockchain_code"}
        )
)
public class SupportedAssetNetworkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "currency_code", nullable = false, length = 32)
    private String currencyCode;

    @Column(name = "blockchain_code", nullable = false, length = 64)
    private String blockchainCode;

    @Column(name = "display_name", nullable = false, length = 128)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "address_format", nullable = false, length = 32)
    private AddressFormat addressFormat;

    @Column(name = "requires_tag", nullable = false)
    private boolean requiresTag;

    @Column(name = "native_pqc", nullable = false)
    private boolean nativePqc;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "min_deposit", nullable = false, precision = 36, scale = 18)
    private BigDecimal minDeposit = new BigDecimal("0.0001");

    @Column(name = "withdrawal_fee", nullable = false, precision = 36, scale = 18)
    private BigDecimal withdrawalFee = BigDecimal.ZERO;

    @Column(name = "min_withdrawal", nullable = false, precision = 36, scale = 18)
    private BigDecimal minWithdrawal = new BigDecimal("0.001");

    @Column(name = "confirmations", nullable = false)
    private int confirmations = 1;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public String getBlockchainCode() { return blockchainCode; }
    public void setBlockchainCode(String blockchainCode) { this.blockchainCode = blockchainCode; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public AddressFormat getAddressFormat() { return addressFormat; }
    public void setAddressFormat(AddressFormat addressFormat) { this.addressFormat = addressFormat; }

    public boolean isRequiresTag() { return requiresTag; }
    public void setRequiresTag(boolean requiresTag) { this.requiresTag = requiresTag; }

    public boolean isNativePqc() { return nativePqc; }
    public void setNativePqc(boolean nativePqc) { this.nativePqc = nativePqc; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public BigDecimal getMinDeposit() { return minDeposit; }
    public void setMinDeposit(BigDecimal minDeposit) { this.minDeposit = minDeposit; }

    public BigDecimal getWithdrawalFee() { return withdrawalFee; }
    public void setWithdrawalFee(BigDecimal withdrawalFee) { this.withdrawalFee = withdrawalFee; }

    public BigDecimal getMinWithdrawal() { return minWithdrawal; }
    public void setMinWithdrawal(BigDecimal minWithdrawal) { this.minWithdrawal = minWithdrawal; }

    public int getConfirmations() { return confirmations; }
    public void setConfirmations(int confirmations) { this.confirmations = confirmations; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
