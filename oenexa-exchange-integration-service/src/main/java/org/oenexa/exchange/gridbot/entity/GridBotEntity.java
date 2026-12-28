package org.oenexa.exchange.gridbot.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "grid_bots")
public class GridBotEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "name", length = 128, nullable = false)
    private String name;

    @Column(name = "exchange_id", length = 32, nullable = false)
    private String exchangeId;

    @Column(name = "symbol", length = 32, nullable = false)
    private String symbol;

    @Column(name = "mode", length = 16, nullable = false)
    private String mode;

    @Column(name = "status", length = 32, nullable = false)
    private String status;

    @Column(name = "lower_price", precision = 24, scale = 8, nullable = false)
    private BigDecimal lowerPrice;

    @Column(name = "upper_price", precision = 24, scale = 8, nullable = false)
    private BigDecimal upperPrice;

    @Column(name = "grid_count", nullable = false)
    private int gridCount;

    @Column(name = "grid_step", precision = 24, scale = 8, nullable = false)
    private BigDecimal gridStep;

    @Column(name = "total_investment_usdt", precision = 24, scale = 8, nullable = false)
    private BigDecimal totalInvestmentUsdt;

    @Column(name = "stop_loss_price", precision = 24, scale = 8)
    private BigDecimal stopLossPrice;

    @Column(name = "take_profit_price", precision = 24, scale = 8)
    private BigDecimal takeProfitPrice;

    @Column(name = "max_daily_loss_usdt", precision = 24, scale = 8)
    private BigDecimal maxDailyLossUsdt;

    @Column(name = "last_price", precision = 24, scale = 8)
    private BigDecimal lastPrice;

    @Column(name = "base_held", precision = 24, scale = 8, nullable = false)
    private BigDecimal baseHeld = BigDecimal.ZERO;

    @Column(name = "cost_basis_usdt", precision = 24, scale = 8, nullable = false)
    private BigDecimal costBasisUsdt = BigDecimal.ZERO;

    @Column(name = "quote_available", precision = 24, scale = 8, nullable = false)
    private BigDecimal quoteAvailable = BigDecimal.ZERO;

    @Column(name = "realized_pnl_usdt", precision = 24, scale = 8, nullable = false)
    private BigDecimal realizedPnlUsdt = BigDecimal.ZERO;

    @Column(name = "daily_realized_pnl_usdt", precision = 24, scale = 8, nullable = false)
    private BigDecimal dailyRealizedPnlUsdt = BigDecimal.ZERO;

    @Column(name = "daily_pnl_date", length = 16, nullable = false)
    private String dailyPnlDate;

    @Column(name = "total_fills", nullable = false)
    private int totalFills;

    @Column(name = "last_tick_at")
    private Instant lastTickAt;

    @Column(name = "last_error", length = 512)
    private String lastError;

    @Column(name = "consecutive_tick_failures", nullable = false)
    private int consecutiveTickFailures;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public GridBotEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getExchangeId() { return exchangeId; }
    public void setExchangeId(String exchangeId) { this.exchangeId = exchangeId; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public BigDecimal getLowerPrice() { return lowerPrice; }
    public void setLowerPrice(BigDecimal lowerPrice) { this.lowerPrice = lowerPrice; }

    public BigDecimal getUpperPrice() { return upperPrice; }
    public void setUpperPrice(BigDecimal upperPrice) { this.upperPrice = upperPrice; }

    public int getGridCount() { return gridCount; }
    public void setGridCount(int gridCount) { this.gridCount = gridCount; }

    public BigDecimal getGridStep() { return gridStep; }
    public void setGridStep(BigDecimal gridStep) { this.gridStep = gridStep; }

    public BigDecimal getTotalInvestmentUsdt() { return totalInvestmentUsdt; }
    public void setTotalInvestmentUsdt(BigDecimal totalInvestmentUsdt) { this.totalInvestmentUsdt = totalInvestmentUsdt; }

    public BigDecimal getStopLossPrice() { return stopLossPrice; }
    public void setStopLossPrice(BigDecimal stopLossPrice) { this.stopLossPrice = stopLossPrice; }

    public BigDecimal getTakeProfitPrice() { return takeProfitPrice; }
    public void setTakeProfitPrice(BigDecimal takeProfitPrice) { this.takeProfitPrice = takeProfitPrice; }

    public BigDecimal getMaxDailyLossUsdt() { return maxDailyLossUsdt; }
    public void setMaxDailyLossUsdt(BigDecimal maxDailyLossUsdt) { this.maxDailyLossUsdt = maxDailyLossUsdt; }

    public BigDecimal getLastPrice() { return lastPrice; }
    public void setLastPrice(BigDecimal lastPrice) { this.lastPrice = lastPrice; }

    public BigDecimal getBaseHeld() { return baseHeld; }
    public void setBaseHeld(BigDecimal baseHeld) { this.baseHeld = baseHeld; }

    public BigDecimal getCostBasisUsdt() { return costBasisUsdt; }
    public void setCostBasisUsdt(BigDecimal costBasisUsdt) { this.costBasisUsdt = costBasisUsdt; }

    public BigDecimal getQuoteAvailable() { return quoteAvailable; }
    public void setQuoteAvailable(BigDecimal quoteAvailable) { this.quoteAvailable = quoteAvailable; }

    public BigDecimal getRealizedPnlUsdt() { return realizedPnlUsdt; }
    public void setRealizedPnlUsdt(BigDecimal realizedPnlUsdt) { this.realizedPnlUsdt = realizedPnlUsdt; }

    public BigDecimal getDailyRealizedPnlUsdt() { return dailyRealizedPnlUsdt; }
    public void setDailyRealizedPnlUsdt(BigDecimal dailyRealizedPnlUsdt) { this.dailyRealizedPnlUsdt = dailyRealizedPnlUsdt; }

    public String getDailyPnlDate() { return dailyPnlDate; }
    public void setDailyPnlDate(String dailyPnlDate) { this.dailyPnlDate = dailyPnlDate; }

    public int getTotalFills() { return totalFills; }
    public void setTotalFills(int totalFills) { this.totalFills = totalFills; }

    public Instant getLastTickAt() { return lastTickAt; }
    public void setLastTickAt(Instant lastTickAt) { this.lastTickAt = lastTickAt; }

    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }

    public int getConsecutiveTickFailures() { return consecutiveTickFailures; }
    public void setConsecutiveTickFailures(int consecutiveTickFailures) { this.consecutiveTickFailures = consecutiveTickFailures; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
