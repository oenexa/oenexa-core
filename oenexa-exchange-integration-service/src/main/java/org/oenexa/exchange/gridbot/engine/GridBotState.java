package org.oenexa.exchange.gridbot.engine;

import org.oenexa.exchange.gridbot.dto.GridBotSnapshot;
import org.oenexa.exchange.gridbot.dto.GridFillDto;
import org.oenexa.exchange.gridbot.model.BotMode;
import org.oenexa.exchange.gridbot.model.BotStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Runtime domain aggregate for an active or persisted 24/7 Spot Grid Bot.
 */
public final class GridBotState {

    private final String id;
    private final String name;
    private final String symbol;
    private final BotMode mode;
    private BotStatus status = BotStatus.CREATED;
    private final BigDecimal lowerPrice;
    private final BigDecimal upperPrice;
    private final int gridCount;
    private final BigDecimal gridStep;
    private final BigDecimal totalInvestmentUsdt;
    private final BigDecimal stopLossPrice;
    private final BigDecimal takeProfitPrice;
    private final BigDecimal maxDailyLossUsdt;
    private BigDecimal lastPrice;
    private BigDecimal baseHeld = BigDecimal.ZERO;
    private BigDecimal costBasisUsdt = BigDecimal.ZERO;
    private BigDecimal quoteAvailable;
    private BigDecimal realizedPnlUsdt = BigDecimal.ZERO;
    private BigDecimal dailyRealizedPnlUsdt = BigDecimal.ZERO;
    private String dailyPnlDate;
    private int totalFills = 0;
    private Instant lastTickAt;
    private String lastError;
    private int consecutiveTickFailures = 0;
    private final List<MutableGridLevel> levels;
    private final List<GridFillDto> recentFills = new ArrayList<>();
    private final Instant createdAt;
    private Instant updatedAt;

    public GridBotState(
            String id,
            String name,
            String symbol,
            BotMode mode,
            BigDecimal lowerPrice,
            BigDecimal upperPrice,
            int gridCount,
            BigDecimal gridStep,
            BigDecimal totalInvestmentUsdt,
            BigDecimal stopLossPrice,
            BigDecimal takeProfitPrice,
            BigDecimal maxDailyLossUsdt,
            BigDecimal lastPrice,
            String dailyPnlDate,
            Instant createdAt,
            List<MutableGridLevel> levels
    ) {
        this.id = id;
        this.name = name;
        this.symbol = symbol;
        this.mode = mode;
        this.lowerPrice = lowerPrice;
        this.upperPrice = upperPrice;
        this.gridCount = gridCount;
        this.gridStep = gridStep;
        this.totalInvestmentUsdt = totalInvestmentUsdt;
        this.stopLossPrice = stopLossPrice;
        this.takeProfitPrice = takeProfitPrice;
        this.maxDailyLossUsdt = maxDailyLossUsdt;
        this.lastPrice = lastPrice;
        this.quoteAvailable = totalInvestmentUsdt;
        this.dailyPnlDate = dailyPnlDate;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
        this.levels = levels;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getSymbol() { return symbol; }
    public BotMode getMode() { return mode; }
    public BotStatus getStatus() { return status; }
    public void setStatus(BotStatus status) { this.status = status; }
    public BigDecimal getLowerPrice() { return lowerPrice; }
    public BigDecimal getUpperPrice() { return upperPrice; }
    public int getGridCount() { return gridCount; }
    public BigDecimal getGridStep() { return gridStep; }
    public BigDecimal getTotalInvestmentUsdt() { return totalInvestmentUsdt; }
    public BigDecimal getStopLossPrice() { return stopLossPrice; }
    public BigDecimal getTakeProfitPrice() { return takeProfitPrice; }
    public BigDecimal getMaxDailyLossUsdt() { return maxDailyLossUsdt; }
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
    public List<MutableGridLevel> getLevels() { return levels; }
    public List<GridFillDto> getRecentFills() { return recentFills; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public void recordFill(GridFillDto fill) {
        totalFills++;
        recentFills.add(0, fill);
        if (recentFills.size() > 50) {
            recentFills.remove(recentFills.size() - 1);
        }
    }

    public BigDecimal computeUnrealizedPnl() {
        if (baseHeld.compareTo(BigDecimal.ZERO) <= 0 || lastPrice == null) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return baseHeld.multiply(lastPrice).subtract(costBasisUsdt).setScale(4, RoundingMode.HALF_UP);
    }

    public GridBotSnapshot toSnapshot(String venueName) {
        return new GridBotSnapshot(
                id,
                name,
                venueName,
                symbol,
                mode,
                status,
                lowerPrice,
                upperPrice,
                gridCount,
                gridStep,
                totalInvestmentUsdt,
                stopLossPrice,
                takeProfitPrice,
                maxDailyLossUsdt,
                lastPrice,
                baseHeld.setScale(6, RoundingMode.HALF_UP),
                quoteAvailable.setScale(4, RoundingMode.HALF_UP),
                realizedPnlUsdt.setScale(4, RoundingMode.HALF_UP),
                dailyRealizedPnlUsdt.setScale(4, RoundingMode.HALF_UP),
                dailyPnlDate,
                computeUnrealizedPnl(),
                totalFills,
                lastTickAt,
                lastError,
                consecutiveTickFailures,
                levels.stream().map(MutableGridLevel::toDto).toList(),
                List.copyOf(recentFills),
                createdAt,
                updatedAt
        );
    }
}
