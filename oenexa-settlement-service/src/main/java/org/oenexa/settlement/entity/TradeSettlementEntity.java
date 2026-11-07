package org.oenexa.settlement.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trade_settlements")
public class TradeSettlementEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "trade_id", length = 128, nullable = false, unique = true)
    private String tradeId;

    @Column(name = "order_id", length = 128, nullable = false)
    private String orderId;

    @Column(name = "buyer_user_id", length = 64, nullable = false)
    private String buyerUserId;

    @Column(name = "seller_user_id", length = 64, nullable = false)
    private String sellerUserId;

    @Column(name = "symbol", length = 32, nullable = false)
    private String symbol;

    @Column(name = "base_currency", length = 16, nullable = false)
    private String baseCurrency;

    @Column(name = "quote_currency", length = 16, nullable = false)
    private String quoteCurrency;

    @Column(name = "price", precision = 24, scale = 8, nullable = false)
    private BigDecimal price;

    @Column(name = "quantity", precision = 24, scale = 8, nullable = false)
    private BigDecimal quantity;

    @Column(name = "quote_amount", precision = 24, scale = 8, nullable = false)
    private BigDecimal quoteAmount;

    @Column(name = "buyer_fee", precision = 24, scale = 8, nullable = false)
    private BigDecimal buyerFee;

    @Column(name = "buyer_fee_currency", length = 16, nullable = false)
    private String buyerFeeCurrency;

    @Column(name = "seller_fee", precision = 24, scale = 8, nullable = false)
    private BigDecimal sellerFee;

    @Column(name = "seller_fee_currency", length = 16, nullable = false)
    private String sellerFeeCurrency;

    @Column(name = "is_external_exchange", nullable = false)
    private Boolean isExternalExchange = false;

    @Column(name = "exchange_id", length = 32)
    private String exchangeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private SettlementStatus status = SettlementStatus.SETTLED;

    @Column(name = "settled_at")
    private Instant settledAt = Instant.now();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (settledAt == null) {
            settledAt = Instant.now();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public TradeSettlementEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTradeId() { return tradeId; }
    public void setTradeId(String tradeId) { this.tradeId = tradeId; }

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public String getBuyerUserId() { return buyerUserId; }
    public void setBuyerUserId(String buyerUserId) { this.buyerUserId = buyerUserId; }

    public String getSellerUserId() { return sellerUserId; }
    public void setSellerUserId(String sellerUserId) { this.sellerUserId = sellerUserId; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { this.baseCurrency = baseCurrency; }

    public String getQuoteCurrency() { return quoteCurrency; }
    public void setQuoteCurrency(String quoteCurrency) { this.quoteCurrency = quoteCurrency; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getQuoteAmount() { return quoteAmount; }
    public void setQuoteAmount(BigDecimal quoteAmount) { this.quoteAmount = quoteAmount; }

    public BigDecimal getBuyerFee() { return buyerFee; }
    public void setBuyerFee(BigDecimal buyerFee) { this.buyerFee = buyerFee; }

    public String getBuyerFeeCurrency() { return buyerFeeCurrency; }
    public void setBuyerFeeCurrency(String buyerFeeCurrency) { this.buyerFeeCurrency = buyerFeeCurrency; }

    public BigDecimal getSellerFee() { return sellerFee; }
    public void setSellerFee(BigDecimal sellerFee) { this.sellerFee = sellerFee; }

    public String getSellerFeeCurrency() { return sellerFeeCurrency; }
    public void setSellerFeeCurrency(String sellerFeeCurrency) { this.sellerFeeCurrency = sellerFeeCurrency; }

    public Boolean getIsExternalExchange() { return isExternalExchange; }
    public void setIsExternalExchange(Boolean externalExchange) { isExternalExchange = externalExchange; }

    public String getExchangeId() { return exchangeId; }
    public void setExchangeId(String exchangeId) { this.exchangeId = exchangeId; }

    public SettlementStatus getStatus() { return status; }
    public void setStatus(SettlementStatus status) { this.status = status; }

    public Instant getSettledAt() { return settledAt; }
    public void setSettledAt(Instant settledAt) { this.settledAt = settledAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
