package org.oenexa.exchange.credentials.entity;

import org.oenexa.exchange.common.model.ExchangeId;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "exchange_credentials")
public class ExchangeCredentialsEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(name = "exchange_id", length = 32, nullable = false)
    private ExchangeId exchangeId;

    @Column(name = "account_label", length = 64, nullable = false)
    private String accountLabel;

    @Column(name = "api_key_encrypted", length = 512, nullable = false)
    private String apiKeyEncrypted;

    @Column(name = "api_secret_encrypted", length = 512, nullable = false)
    private String apiSecretEncrypted;

    @Column(name = "passphrase_encrypted", length = 512)
    private String passphraseEncrypted;

    @Column(name = "is_testnet", nullable = false)
    private Boolean isTestnet = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private ExchangeCredentialsStatus status = ExchangeCredentialsStatus.ACTIVE;

    @Column(name = "trading_enabled", nullable = false)
    private Boolean tradingEnabled = true;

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

    public ExchangeCredentialsEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public ExchangeId getExchangeId() { return exchangeId; }
    public void setExchangeId(ExchangeId exchangeId) { this.exchangeId = exchangeId; }

    public String getAccountLabel() { return accountLabel; }
    public void setAccountLabel(String accountLabel) { this.accountLabel = accountLabel; }

    public String getApiKeyEncrypted() { return apiKeyEncrypted; }
    public void setApiKeyEncrypted(String apiKeyEncrypted) { this.apiKeyEncrypted = apiKeyEncrypted; }

    public String getApiSecretEncrypted() { return apiSecretEncrypted; }
    public void setApiSecretEncrypted(String apiSecretEncrypted) { this.apiSecretEncrypted = apiSecretEncrypted; }

    public String getPassphraseEncrypted() { return passphraseEncrypted; }
    public void setPassphraseEncrypted(String passphraseEncrypted) { this.passphraseEncrypted = passphraseEncrypted; }

    public Boolean getIsTestnet() { return isTestnet; }
    public void setIsTestnet(Boolean testnet) { isTestnet = testnet; }

    public ExchangeCredentialsStatus getStatus() { return status; }
    public void setStatus(ExchangeCredentialsStatus status) { this.status = status; }

    public Boolean getTradingEnabled() { return tradingEnabled; }
    public void setTradingEnabled(Boolean tradingEnabled) { this.tradingEnabled = tradingEnabled; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
