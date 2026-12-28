package org.oenexa.exchange.bot;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class GridBotModels {

    private GridBotModels() {}

    public enum BotMode {
        PAPER,
        LIVE
    }

    public enum BotStatus {
        CREATED,
        RUNNING,
        PAUSED,
        STOPPED,
        STOP_LOSS_TRIGGERED,
        TAKE_PROFIT_TRIGGERED,
        KILL_SWITCHED
    }

    public enum GridSide {
        BUY,
        SELL
    }

    public record CreateGridBotRequest(
            String name,
            String symbol,
            BigDecimal lowerPrice,
            BigDecimal upperPrice,
            Integer gridCount,
            BigDecimal totalInvestmentUsdt,
            BigDecimal stopLossPrice,
            BigDecimal takeProfitPrice,
            BigDecimal maxDailyLossUsdt,
            BotMode mode
    ) {}

    public record GridLevelDto(
            int index,
            BigDecimal price,
            GridSide side,
            BigDecimal quantity,
            boolean filled,
            String pendingOrderId,
            GridSide pendingOrderSide,
            String lastOrderId,
            Instant lastFilledAt
    ) {}

    public record GridFillDto(
            String id,
            String botId,
            int gridIndex,
            GridSide side,
            BigDecimal price,
            BigDecimal quantity,
            BigDecimal quoteValueUsdt,
            BigDecimal realizedProfitUsdt,
            String exchangeOrderId,
            Instant executedAt
    ) {}

    public record GridBotSnapshot(
            String id,
            String name,
            String exchange,
            String symbol,
            BotMode mode,
            BotStatus status,
            BigDecimal lowerPrice,
            BigDecimal upperPrice,
            int gridCount,
            BigDecimal gridStep,
            BigDecimal totalInvestmentUsdt,
            BigDecimal stopLossPrice,
            BigDecimal takeProfitPrice,
            BigDecimal maxDailyLossUsdt,
            BigDecimal lastPrice,
            BigDecimal baseHeld,
            BigDecimal quoteAvailable,
            BigDecimal realizedPnlUsdt,
            BigDecimal dailyRealizedPnlUsdt,
            String dailyPnlDate,
            BigDecimal unrealizedPnlUsdt,
            int totalFills,
            Instant lastTickAt,
            String lastError,
            int consecutiveTickFailures,
            List<GridLevelDto> levels,
            List<GridFillDto> recentFills,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record BotEngineStatusDto(
            String exchange,
            boolean apiKeyConfigured,
            boolean demoModeDefault,
            boolean liveTradingEnabled,
            boolean killSwitchActive,
            String circuitBreakerState,
            int circuitConsecutiveFailures,
            int auditLogCount,
            int totalBots,
            int runningBots,
            BigDecimal totalRealizedPnlUsdt,
            Instant checkedAt
    ) {}
}
