package org.oenexa.exchange.gridbot.dto;

import java.math.BigDecimal;
import java.time.Instant;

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
