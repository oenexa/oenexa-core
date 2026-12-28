package org.oenexa.exchange.market.entity;

import org.oenexa.exchange.common.model.ExchangeId;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "exchange_accounts")
public class ExchangeAccountEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(name = "exchange_id", length = 32, nullable = false, unique = true)
    private ExchangeId exchangeId;

    @Column(name = "exchange_name", length = 64, nullable = false)
    private String exchangeName;

    @Column(name = "account_tier", length = 32, nullable = false)
    private String accountTier = "TIER_1";

    @Column(name = "maker_fee_rate", precision = 10, scale = 6, nullable = false)
    private BigDecimal makerFeeRate = new BigDecimal("0.001000");

    @Column(name = "taker_fee_rate", precision = 10, scale = 6, nullable = false)
    private BigDecimal takerFeeRate = new BigDecimal("0.001000");

    @Column(name = "last_latency_ms", nullable = false)
    private Integer lastLatencyMs = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private ExchangeAccountStatus status = ExchangeAccountStatus.ONLINE;

    @Column(name = "websocket_connected", nullable = false)
    private Boolean websocketConnected = false;

    @Column(name = "supported_symbols", columnDefinition = "TEXT", nullable = false)
    private String supportedSymbols;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        updatedAt = Instant.now();
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }

    public ExchangeAccountEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public ExchangeId getExchangeId() { return exchangeId; }
    public void setExchangeId(ExchangeId exchangeId) { this.exchangeId = exchangeId; }

    public String getExchangeName() { return exchangeName; }
    public void setExchangeName(String exchangeName) { this.exchangeName = exchangeName; }

    public String getAccountTier() { return accountTier; }
    public void setAccountTier(String accountTier) { this.accountTier = accountTier; }

    public BigDecimal getMakerFeeRate() { return makerFeeRate; }
    public void setMakerFeeRate(BigDecimal makerFeeRate) { this.makerFeeRate = makerFeeRate; }

    public BigDecimal getTakerFeeRate() { return takerFeeRate; }
    public void setTakerFeeRate(BigDecimal takerFeeRate) { this.takerFeeRate = takerFeeRate; }

    public Integer getLastLatencyMs() { return lastLatencyMs; }
    public void setLastLatencyMs(Integer lastLatencyMs) { this.lastLatencyMs = lastLatencyMs; }

    public ExchangeAccountStatus getStatus() { return status; }
    public void setStatus(ExchangeAccountStatus status) { this.status = status; }

    public Boolean getWebsocketConnected() { return websocketConnected; }
    public void setWebsocketConnected(Boolean websocketConnected) { this.websocketConnected = websocketConnected; }

    public String getSupportedSymbols() { return supportedSymbols; }
    public void setSupportedSymbols(String supportedSymbols) { this.supportedSymbols = supportedSymbols; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
