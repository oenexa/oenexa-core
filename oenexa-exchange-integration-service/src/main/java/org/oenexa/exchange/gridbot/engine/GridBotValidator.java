package org.oenexa.exchange.gridbot.engine;

import org.oenexa.exchange.gridbot.dto.CreateGridBotRequest;
import org.oenexa.exchange.gridbot.model.BotMode;
import org.oenexa.exchange.gridbot.model.GridSide;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Validates Spot Grid Bot creation payloads, normalizes symbols, and builds initial grid levels.
 */
public final class GridBotValidator {

    public String normalizeSymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("symbol is required (e.g., BTC-USDT).");
        }
        String clean = symbol.trim().toUpperCase(Locale.ROOT).replace("_", "-").replace("/", "-");
        if (!clean.contains("-") && clean.endsWith("USDT") && clean.length() > 4) {
            clean = clean.substring(0, clean.length() - 4) + "-USDT";
        }
        return clean;
    }

    public int validateRequest(
            CreateGridBotRequest req,
            BotMode mode,
            boolean liveTradingEnabled,
            int minGrids,
            int maxGrids,
            BigDecimal minInvestment,
            BigDecimal maxInvestment
    ) {
        if (mode == BotMode.LIVE && !liveTradingEnabled) {
            throw new IllegalStateException(
                    "LIVE mode is fail-closed. Configure BITGET_API_KEY, BITGET_API_SECRET, BITGET_PASSPHRASE and BITGET_LIVE_TRADING_ENABLED=true."
            );
        }
        if (req.lowerPrice() == null || req.upperPrice() == null
                || req.lowerPrice().compareTo(BigDecimal.ZERO) <= 0
                || req.upperPrice().compareTo(req.lowerPrice()) <= 0) {
            throw new IllegalArgumentException("upperPrice must be strictly greater than lowerPrice (> 0).");
        }
        int gridCount = req.gridCount() != null ? req.gridCount() : 10;
        if (gridCount < minGrids || gridCount > maxGrids) {
            throw new IllegalArgumentException("gridCount must be between " + minGrids + " and " + maxGrids + ".");
        }
        if (req.totalInvestmentUsdt() == null
                || req.totalInvestmentUsdt().compareTo(minInvestment) < 0
                || req.totalInvestmentUsdt().compareTo(maxInvestment) > 0) {
            throw new IllegalArgumentException("totalInvestmentUsdt must be between " + minInvestment + " and " + maxInvestment + " USDT.");
        }
        if (req.stopLossPrice() != null && req.stopLossPrice().compareTo(req.lowerPrice()) >= 0) {
            throw new IllegalArgumentException("stopLossPrice must be below lowerPrice.");
        }
        if (req.takeProfitPrice() != null && req.takeProfitPrice().compareTo(req.upperPrice()) <= 0) {
            throw new IllegalArgumentException("takeProfitPrice must be above upperPrice.");
        }
        if (req.maxDailyLossUsdt() != null && req.maxDailyLossUsdt().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("maxDailyLossUsdt must be positive.");
        }
        return gridCount;
    }

    public List<MutableGridLevel> buildLevels(
            BigDecimal lowerPrice,
            BigDecimal gridStep,
            int gridCount,
            BigDecimal totalInvestmentUsdt,
            BigDecimal currentPrice
    ) {
        BigDecimal perGridQuote = totalInvestmentUsdt
                .divide(BigDecimal.valueOf(gridCount), 6, RoundingMode.HALF_UP);
        List<MutableGridLevel> levels = new ArrayList<>(gridCount);
        for (int i = 0; i < gridCount; i++) {
            BigDecimal levelPrice = lowerPrice
                    .add(gridStep.multiply(BigDecimal.valueOf(i)))
                    .setScale(4, RoundingMode.HALF_UP);
            BigDecimal qty = perGridQuote.divide(levelPrice, 6, RoundingMode.DOWN);
            GridSide side = levelPrice.compareTo(currentPrice) <= 0 ? GridSide.BUY : GridSide.SELL;
            levels.add(new MutableGridLevel(i, levelPrice, side, qty));
        }
        return levels;
    }
}
