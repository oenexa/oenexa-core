package org.oenexa.exchange.bot;

import org.oenexa.exchange.bot.GridBotModels.*;
import org.oenexa.exchange.connector.BitgetConnector;
import org.oenexa.exchange.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.entity.ExchangeId;
import org.oenexa.exchange.entity.OrderSide;
import org.oenexa.exchange.entity.OrderType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Spot Grid Trading Bot Engine for Bitget (Paper/Demo by default, fail-closed for Live).
 * Enforces strict price-range validation, Stop-Loss / Take-Profit / Max-Daily-Loss guards,
 * and a global emergency Kill Switch.
 */
@Service
public class GridBotEngineService {

    private static final Logger log = LoggerFactory.getLogger(GridBotEngineService.class);
    @Value("${oenexa.bot.grid.min-grids:2}")
    private int minGrids = 2;

    @Value("${oenexa.bot.grid.max-grids:100}")
    private int maxGrids = 100;

    @Value("${oenexa.bot.grid.min-investment:10}")
    private BigDecimal minInvestment = new BigDecimal("10");

    @Value("${oenexa.bot.grid.max-investment:1000000}")
    private BigDecimal maxInvestment = new BigDecimal("1000000");

    private final BitgetConnector bitgetConnector;
    private final Map<String, GridBotState> bots = new ConcurrentHashMap<>();
    private final AtomicBoolean killSwitchActive = new AtomicBoolean(false);

    public GridBotEngineService(BitgetConnector bitgetConnector) {
        this.bitgetConnector = bitgetConnector;
    }

    public BotEngineStatusDto getStatus() {
        int running = 0;
        BigDecimal totalPnl = BigDecimal.ZERO;
        for (GridBotState state : bots.values()) {
            synchronized (state) {
                if (state.status == BotStatus.RUNNING) {
                    running++;
                }
                totalPnl = totalPnl.add(state.realizedPnlUsdt);
            }
        }
        return new BotEngineStatusDto(
                ExchangeId.BITGET.name(),
                bitgetConnector.isApiKeyConfigured(),
                bitgetConnector.isDemoModeDefault(),
                bitgetConnector.isLiveTradingEnabled(),
                killSwitchActive.get(),
                bots.size(),
                running,
                totalPnl.setScale(4, RoundingMode.HALF_UP),
                Instant.now()
        );
    }

    public List<GridBotSnapshot> listBots() {
        List<GridBotSnapshot> out = new ArrayList<>();
        for (GridBotState state : bots.values()) {
            synchronized (state) {
                out.add(state.toSnapshot());
            }
        }
        out.sort(Comparator.comparing(GridBotSnapshot::createdAt).reversed());
        return out;
    }

    public GridBotSnapshot getBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            return state.toSnapshot();
        }
    }

    public GridBotSnapshot createBot(CreateGridBotRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Bot configuration payload is required.");
        }
        if (killSwitchActive.get()) {
            throw new IllegalStateException("Global Kill Switch is active. Disarm Kill Switch before creating bots.");
        }

        String symbol = normalizeSymbol(req.symbol());
        BotMode mode = req.mode() != null ? req.mode() : BotMode.PAPER;
        if (mode == BotMode.LIVE && !bitgetConnector.isLiveTradingEnabled()) {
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

        BigDecimal currentPrice = bitgetConnector.getPrice(symbol);
        BigDecimal gridStep = req.upperPrice().subtract(req.lowerPrice())
                .divide(BigDecimal.valueOf(gridCount - 1L), 6, RoundingMode.HALF_UP);
        BigDecimal perGridQuote = req.totalInvestmentUsdt()
                .divide(BigDecimal.valueOf(gridCount), 6, RoundingMode.HALF_UP);

        List<MutableGridLevel> levels = new ArrayList<>(gridCount);
        for (int i = 0; i < gridCount; i++) {
            BigDecimal levelPrice = req.lowerPrice()
                    .add(gridStep.multiply(BigDecimal.valueOf(i)))
                    .setScale(4, RoundingMode.HALF_UP);
            BigDecimal qty = perGridQuote.divide(levelPrice, 6, RoundingMode.DOWN);
            GridSide side = levelPrice.compareTo(currentPrice) <= 0 ? GridSide.BUY : GridSide.SELL;
            levels.add(new MutableGridLevel(i, levelPrice, side, qty));
        }

        String id = "bot_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String name = (req.name() != null && !req.name().isBlank())
                ? req.name().trim().substring(0, Math.min(64, req.name().trim().length()))
                : symbol + " Spot Grid (" + mode.name() + ")";

        GridBotState state = new GridBotState(
                id,
                name,
                symbol,
                mode,
                req.lowerPrice().setScale(4, RoundingMode.HALF_UP),
                req.upperPrice().setScale(4, RoundingMode.HALF_UP),
                gridCount,
                gridStep.setScale(4, RoundingMode.HALF_UP),
                req.totalInvestmentUsdt().setScale(2, RoundingMode.HALF_UP),
                req.stopLossPrice() != null ? req.stopLossPrice().setScale(4, RoundingMode.HALF_UP) : null,
                req.takeProfitPrice() != null ? req.takeProfitPrice().setScale(4, RoundingMode.HALF_UP) : null,
                req.maxDailyLossUsdt() != null ? req.maxDailyLossUsdt().setScale(2, RoundingMode.HALF_UP) : null,
                currentPrice,
                levels
        );

        bots.put(id, state);
        return state.toSnapshot();
    }

    public GridBotSnapshot startBot(String botId) {
        if (killSwitchActive.get()) {
            throw new IllegalStateException("Global Kill Switch is active. Disarm before starting bots.");
        }
        GridBotState state = requireBot(botId);
        synchronized (state) {
            if (state.mode == BotMode.LIVE && !bitgetConnector.isLiveTradingEnabled()) {
                throw new IllegalStateException("LIVE mode is fail-closed; Bitget live credentials are not enabled.");
            }
            state.status = BotStatus.RUNNING;
            state.updatedAt = Instant.now();
            return state.toSnapshot();
        }
    }

    public GridBotSnapshot pauseBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            if (state.status == BotStatus.RUNNING) {
                state.status = BotStatus.PAUSED;
                state.updatedAt = Instant.now();
            }
            return state.toSnapshot();
        }
    }

    public GridBotSnapshot stopBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            state.status = BotStatus.STOPPED;
            state.updatedAt = Instant.now();
            return state.toSnapshot();
        }
    }

    public void deleteBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            if (state.status == BotStatus.RUNNING) {
                throw new IllegalStateException("Stop or pause the bot before deleting it.");
            }
        }
        bots.remove(botId);
    }

    public BotEngineStatusDto setKillSwitch(boolean active) {
        killSwitchActive.set(active);
        if (active) {
            for (GridBotState state : bots.values()) {
                synchronized (state) {
                    if (state.status == BotStatus.RUNNING || state.status == BotStatus.PAUSED) {
                        state.status = BotStatus.KILL_SWITCHED;
                        state.updatedAt = Instant.now();
                    }
                }
            }
            log.warn("GLOBAL KILL SWITCH ACTIVATED — all Bitget trading bots halted.");
        }
        return getStatus();
    }

    /**
     * Evaluates a single market price tick for a running Grid bot.
     * In PAPER mode, an optional simulatedPrice can be supplied for testing/backtesting.
     */
    public GridBotSnapshot evaluateTick(String botId, BigDecimal simulatedPrice) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            if (state.status != BotStatus.RUNNING) {
                return state.toSnapshot();
            }
            if (killSwitchActive.get()) {
                state.status = BotStatus.KILL_SWITCHED;
                state.updatedAt = Instant.now();
                return state.toSnapshot();
            }

            BigDecimal price;
            if (simulatedPrice != null && simulatedPrice.compareTo(BigDecimal.ZERO) > 0) {
                if (state.mode == BotMode.LIVE) {
                    throw new IllegalArgumentException("simulatedPrice is only permitted in PAPER mode.");
                }
                price = simulatedPrice.setScale(4, RoundingMode.HALF_UP);
            } else {
                price = bitgetConnector.getPrice(state.symbol);
            }

            state.lastPrice = price;
            state.updatedAt = Instant.now();

            // Risk Guard 1: Stop-Loss
            if (state.stopLossPrice != null && price.compareTo(state.stopLossPrice) <= 0) {
                state.status = BotStatus.STOP_LOSS_TRIGGERED;
                log.warn("Bot {} triggered Stop-Loss at {}", state.id, price);
                return state.toSnapshot();
            }

            // Risk Guard 2: Take-Profit
            if (state.takeProfitPrice != null && price.compareTo(state.takeProfitPrice) >= 0) {
                state.status = BotStatus.TAKE_PROFIT_TRIGGERED;
                log.info("Bot {} triggered Take-Profit at {}", state.id, price);
                return state.toSnapshot();
            }

            ExchangeCredentialsEntity creds = new ExchangeCredentialsEntity();
            creds.setExchangeId(ExchangeId.BITGET);
            creds.setIsTestnet(state.mode == BotMode.PAPER);

            // Evaluate BUY levels crossed downward (buy at level[i], arm SELL at level[i+1])
            for (int idx = 0; idx < state.levels.size(); idx++) {
                MutableGridLevel level = state.levels.get(idx);
                if (level.side == GridSide.BUY && !level.filled && price.compareTo(level.price) <= 0) {
                    BigDecimal quoteCost = level.price.multiply(level.quantity).setScale(4, RoundingMode.HALF_UP);
                    if (state.quoteAvailable.compareTo(quoteCost) >= 0 && level.quantity.compareTo(BigDecimal.ZERO) > 0) {
                        ExchangeOrderResponseDto resp = submitGridOrder(state, OrderSide.BUY, level.quantity, level.price, creds);
                        state.quoteAvailable = state.quoteAvailable.subtract(quoteCost);
                        state.baseHeld = state.baseHeld.add(level.quantity);
                        state.costBasisUsdt = state.costBasisUsdt.add(quoteCost);

                        level.filled = true;
                        level.lastOrderId = resp.exchangeOrderId();
                        level.lastFilledAt = Instant.now();

                        // Arm the next higher grid level to take profit (buy low -> sell 1 grid higher)
                        if (idx + 1 < state.levels.size()) {
                            MutableGridLevel upper = state.levels.get(idx + 1);
                            upper.side = GridSide.SELL;
                            upper.filled = false;
                        }

                        state.recordFill(new GridFillDto(
                                UUID.randomUUID().toString(),
                                state.id,
                                level.index,
                                GridSide.BUY,
                                level.price,
                                level.quantity,
                                quoteCost,
                                BigDecimal.ZERO,
                                resp.exchangeOrderId(),
                                Instant.now()
                        ));
                    }
                }
            }

            // Evaluate SELL levels crossed upward (sell at level[i], re-arm BUY at level[i-1])
            for (int idx = 0; idx < state.levels.size(); idx++) {
                MutableGridLevel level = state.levels.get(idx);
                if (level.side == GridSide.SELL && !level.filled && price.compareTo(level.price) >= 0) {
                    if (state.baseHeld.compareTo(level.quantity) >= 0 && level.quantity.compareTo(BigDecimal.ZERO) > 0) {
                        ExchangeOrderResponseDto resp = submitGridOrder(state, OrderSide.SELL, level.quantity, level.price, creds);
                        BigDecimal quoteProceeds = level.price.multiply(level.quantity).setScale(4, RoundingMode.HALF_UP);
                        BigDecimal avgCostPerUnit = state.baseHeld.compareTo(BigDecimal.ZERO) > 0
                                ? state.costBasisUsdt.divide(state.baseHeld, 6, RoundingMode.HALF_UP)
                                : level.price.subtract(state.gridStep);
                        BigDecimal soldCost = avgCostPerUnit.multiply(level.quantity).setScale(4, RoundingMode.HALF_UP);
                        BigDecimal profit = quoteProceeds.subtract(soldCost).setScale(4, RoundingMode.HALF_UP);

                        state.baseHeld = state.baseHeld.subtract(level.quantity);
                        state.costBasisUsdt = state.costBasisUsdt.subtract(soldCost).max(BigDecimal.ZERO);
                        state.quoteAvailable = state.quoteAvailable.add(quoteProceeds);
                        state.realizedPnlUsdt = state.realizedPnlUsdt.add(profit);

                        level.filled = true;
                        level.lastOrderId = resp.exchangeOrderId();
                        level.lastFilledAt = Instant.now();

                        // Re-arm the adjacent lower grid level to buy on next dip
                        if (idx - 1 >= 0) {
                            MutableGridLevel lower = state.levels.get(idx - 1);
                            lower.side = GridSide.BUY;
                            lower.filled = false;
                        }

                        state.recordFill(new GridFillDto(
                                UUID.randomUUID().toString(),
                                state.id,
                                level.index,
                                GridSide.SELL,
                                level.price,
                                level.quantity,
                                quoteProceeds,
                                profit,
                                resp.exchangeOrderId(),
                                Instant.now()
                        ));
                    }
                }
            }

            // Risk Guard 3: Max Daily Loss
            if (state.maxDailyLossUsdt != null) {
                BigDecimal totalPnl = state.realizedPnlUsdt.add(state.computeUnrealizedPnl());
                if (totalPnl.compareTo(state.maxDailyLossUsdt.negate()) <= 0) {
                    state.status = BotStatus.STOP_LOSS_TRIGGERED;
                    log.warn("Bot {} hit maxDailyLossUsdt ({} <= -{})", state.id, totalPnl, state.maxDailyLossUsdt);
                }
            }

            return state.toSnapshot();
        }
    }

    @Scheduled(fixedDelayString = "${oenexa.bots.tick-interval-ms:5000}")
    public void scheduledTickAllRunningBots() {
        if (killSwitchActive.get()) {
            return;
        }
        for (String botId : bots.keySet()) {
            try {
                GridBotState state = bots.get(botId);
                if (state != null && state.status == BotStatus.RUNNING) {
                    evaluateTick(botId, null);
                }
            } catch (Exception e) {
                log.debug("Scheduled tick skipped for bot {}: {}", botId, e.getMessage());
            }
        }
    }

    private ExchangeOrderResponseDto submitGridOrder(
            GridBotState state,
            OrderSide side,
            BigDecimal quantity,
            BigDecimal price,
            ExchangeCredentialsEntity creds
    ) {
        String clientOrderId = "grid_" + state.id + "_" + UUID.randomUUID().toString().substring(0, 8);
        ExchangeOrderRequestDto req = new ExchangeOrderRequestDto(
                clientOrderId,
                state.symbol,
                side,
                OrderType.LIMIT,
                price,
                quantity
        );
        return bitgetConnector.placeOrder(req, creds);
    }

    private GridBotState requireBot(String botId) {
        GridBotState state = bots.get(botId);
        if (state == null) {
            throw new IllegalArgumentException("Trading bot '" + botId + "' not found.");
        }
        return state;
    }

    private static String normalizeSymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("symbol is required (e.g., BTC-USDT).");
        }
        String clean = symbol.trim().toUpperCase().replace("_", "-").replace("/", "-");
        if (!clean.contains("-") && clean.endsWith("USDT") && clean.length() > 4) {
            clean = clean.substring(0, clean.length() - 4) + "-USDT";
        }
        return clean;
    }

    private static final class MutableGridLevel {
        final int index;
        final BigDecimal price;
        GridSide side;
        final BigDecimal quantity;
        boolean filled;
        String lastOrderId;
        Instant lastFilledAt;

        MutableGridLevel(int index, BigDecimal price, GridSide side, BigDecimal quantity) {
            this.index = index;
            this.price = price;
            this.side = side;
            this.quantity = quantity;
        }

        GridLevelDto toDto() {
            return new GridLevelDto(index, price, side, quantity, filled, lastOrderId, lastFilledAt);
        }
    }

    private static final class GridBotState {
        final String id;
        final String name;
        final String symbol;
        final BotMode mode;
        BotStatus status = BotStatus.CREATED;
        final BigDecimal lowerPrice;
        final BigDecimal upperPrice;
        final int gridCount;
        final BigDecimal gridStep;
        final BigDecimal totalInvestmentUsdt;
        final BigDecimal stopLossPrice;
        final BigDecimal takeProfitPrice;
        final BigDecimal maxDailyLossUsdt;
        BigDecimal lastPrice;
        BigDecimal baseHeld = BigDecimal.ZERO;
        BigDecimal costBasisUsdt = BigDecimal.ZERO;
        BigDecimal quoteAvailable;
        BigDecimal realizedPnlUsdt = BigDecimal.ZERO;
        int totalFills = 0;
        final List<MutableGridLevel> levels;
        final List<GridFillDto> recentFills = new ArrayList<>();
        final Instant createdAt = Instant.now();
        Instant updatedAt = Instant.now();

        GridBotState(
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
            this.levels = levels;
        }

        void recordFill(GridFillDto fill) {
            totalFills++;
            recentFills.add(0, fill);
            if (recentFills.size() > 50) {
                recentFills.remove(recentFills.size() - 1);
            }
        }

        BigDecimal computeUnrealizedPnl() {
            if (baseHeld.compareTo(BigDecimal.ZERO) <= 0 || lastPrice == null) {
                return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
            }
            return baseHeld.multiply(lastPrice).subtract(costBasisUsdt).setScale(4, RoundingMode.HALF_UP);
        }

        GridBotSnapshot toSnapshot() {
            return new GridBotSnapshot(
                    id,
                    name,
                    ExchangeId.BITGET.name(),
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
                    computeUnrealizedPnl(),
                    totalFills,
                    levels.stream().map(MutableGridLevel::toDto).toList(),
                    List.copyOf(recentFills),
                    createdAt,
                    updatedAt
            );
        }
    }
}
