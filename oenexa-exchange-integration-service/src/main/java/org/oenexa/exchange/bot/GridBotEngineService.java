package org.oenexa.exchange.bot;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.oenexa.exchange.bot.GridBotModels.*;
import org.oenexa.exchange.bot.GridBotPersistenceStore.PersistedGridBot;
import org.oenexa.exchange.connector.BitgetConnector;
import org.oenexa.exchange.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.entity.BotEngineStateEntity;
import org.oenexa.exchange.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.entity.ExchangeId;
import org.oenexa.exchange.entity.ExchangeOrderStatus;
import org.oenexa.exchange.entity.GridBotEntity;
import org.oenexa.exchange.entity.GridBotFillEntity;
import org.oenexa.exchange.entity.GridBotLevelEntity;
import org.oenexa.exchange.entity.OrderSide;
import org.oenexa.exchange.entity.OrderType;
import org.oenexa.exchange.service.ExchangeCircuitBreakerAndKillSwitchService;
import org.oenexa.exchange.service.ExchangeCircuitBreakerAndKillSwitchService.KillSwitchAuditEntry;
import org.oenexa.exchange.service.ExchangeCircuitBreakerAndKillSwitchService.VenueCircuitMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 24/7 Self-Hosted Spot Grid Trading Bot Engine for Bitget.
 *
 * <p>Key operational guarantees:
 * <ul>
 *   <li>Paper/Demo by default, strictly fail-closed for LIVE mode.</li>
 *   <li>JPA-backed persistence for bots, grid levels, fills, and kill-switch state with automatic startup recovery.</li>
 *   <li>Wired to {@link ExchangeCircuitBreakerAndKillSwitchService} for venue circuit breaking and SHA3-256 audit logs.</li>
 *   <li>Live order-status reconciliation so resting Bitget LIMIT orders are never booked as phantom fills.</li>
 *   <li>Strict live Bitget pricing in LIVE mode (no cross-exchange or static price fallback).</li>
 *   <li>UTC-day rolling daily-loss guard and graceful shutdown handling.</li>
 * </ul>
 */
@Service
public class GridBotEngineService {

    private static final Logger log = LoggerFactory.getLogger(GridBotEngineService.class);
    static final String ENGINE_STATE_KEY = "BITGET_GRID";
    static final String VENUE_BITGET = ExchangeId.BITGET.name();

    @Value("${oenexa.bot.grid.min-grids:2}")
    private int minGrids = 2;

    @Value("${oenexa.bot.grid.max-grids:100}")
    private int maxGrids = 100;

    @Value("${oenexa.bot.grid.min-investment:10}")
    private BigDecimal minInvestment = new BigDecimal("10");

    @Value("${oenexa.bot.grid.max-investment:1000000}")
    private BigDecimal maxInvestment = new BigDecimal("1000000");

    private final BitgetConnector bitgetConnector;
    private final ExchangeCircuitBreakerAndKillSwitchService circuitBreakerService;
    private final GridBotPersistenceStore persistenceStore;
    private final Clock clock;

    private final Map<String, GridBotState> bots = new ConcurrentHashMap<>();
    private final AtomicBoolean killSwitchActive = new AtomicBoolean(false);
    private final AtomicBoolean shuttingDown = new AtomicBoolean(false);

    @Autowired
    public GridBotEngineService(
            BitgetConnector bitgetConnector,
            ExchangeCircuitBreakerAndKillSwitchService circuitBreakerService,
            GridBotPersistenceStore persistenceStore
    ) {
        this(bitgetConnector, circuitBreakerService, persistenceStore, Clock.systemUTC());
    }

    public GridBotEngineService(
            BitgetConnector bitgetConnector,
            ExchangeCircuitBreakerAndKillSwitchService circuitBreakerService,
            GridBotPersistenceStore persistenceStore,
            Clock clock
    ) {
        this.bitgetConnector = bitgetConnector;
        this.circuitBreakerService = circuitBreakerService;
        this.persistenceStore = persistenceStore;
        this.clock = clock;
    }

    @PostConstruct
    public void recoverFromPersistence() {
        Instant now = clock.instant();
        persistenceStore.loadEngineState(ENGINE_STATE_KEY).ifPresent(savedState -> {
            if (savedState.isKillSwitchActive()) {
                killSwitchActive.set(true);
                String actor = isBlank(savedState.getKillSwitchActor()) ? "STARTUP_RECOVERY" : savedState.getKillSwitchActor();
                String reason = isBlank(savedState.getKillSwitchReason())
                        ? "Restored active kill switch from persistent state"
                        : savedState.getKillSwitchReason();
                circuitBreakerService.engageVenueKillSwitch(VENUE_BITGET, actor, reason);
            }
        });

        int recoveredRunning = 0;
        for (PersistedGridBot persisted : persistenceStore.loadAllBots()) {
            GridBotState state = GridBotState.fromEntities(persisted);
            boolean modified = false;
            if (killSwitchActive.get() && (state.status == BotStatus.RUNNING || state.status == BotStatus.PAUSED)) {
                state.status = BotStatus.KILL_SWITCHED;
                state.updatedAt = now;
                modified = true;
            } else if (state.status == BotStatus.RUNNING
                    && state.mode == BotMode.LIVE
                    && !bitgetConnector.isLiveTradingEnabled()) {
                state.status = BotStatus.PAUSED;
                state.lastError = "LIVE mode fail-closed on restart: Bitget live trading is disabled.";
                state.updatedAt = now;
                modified = true;
            }
            if (state.status == BotStatus.RUNNING) {
                recoveredRunning++;
            }
            bots.put(state.id, state);
            if (modified) {
                persistState(state, List.of());
            }
        }
        log.info("Recovered {} Grid bot(s) from persistence ({} running, killSwitchActive={}).",
                bots.size(), recoveredRunning, killSwitchActive.get());
    }

    @PreDestroy
    public void onShutdown() {
        shuttingDown.set(true);
        log.info("GridBotEngineService shutting down gracefully; {} bot(s) remain persisted for next startup.", bots.size());
    }

    public BotEngineStatusDto getStatus() {
        Instant now = clock.instant();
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
        VenueCircuitMetrics metrics = circuitBreakerService.getVenueMetrics(VENUE_BITGET, now);
        return new BotEngineStatusDto(
                VENUE_BITGET,
                bitgetConnector.isApiKeyConfigured(),
                bitgetConnector.isDemoModeDefault(),
                bitgetConnector.isLiveTradingEnabled(),
                killSwitchActive.get() || metrics.killSwitchActive(),
                metrics.state().name(),
                metrics.consecutiveFailures(),
                circuitBreakerService.getAuditLog().size(),
                bots.size(),
                running,
                totalPnl.setScale(4, RoundingMode.HALF_UP),
                now
        );
    }

    public VenueCircuitMetrics getCircuitBreakerMetrics() {
        return circuitBreakerService.getVenueMetrics(VENUE_BITGET, clock.instant());
    }

    public List<KillSwitchAuditEntry> getAuditLog() {
        return circuitBreakerService.getAuditLog();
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
        if (isKillSwitchEngaged()) {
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

        BigDecimal currentPrice = mode == BotMode.LIVE
                ? bitgetConnector.getLivePriceStrict(symbol)
                : bitgetConnector.getPrice(symbol);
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
        Instant now = clock.instant();
        String todayUtc = utcDateString(now);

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
                todayUtc,
                now,
                levels
        );

        bots.put(id, state);
        persistState(state, List.of());
        return state.toSnapshot();
    }

    public GridBotSnapshot startBot(String botId) {
        if (isKillSwitchEngaged()) {
            throw new IllegalStateException("Global Kill Switch is active. Disarm before starting bots.");
        }
        GridBotState state = requireBot(botId);
        synchronized (state) {
            if (state.mode == BotMode.LIVE && !bitgetConnector.isLiveTradingEnabled()) {
                throw new IllegalStateException("LIVE mode is fail-closed; Bitget live credentials are not enabled.");
            }
            state.status = BotStatus.RUNNING;
            state.lastError = null;
            state.updatedAt = clock.instant();
            persistState(state, List.of());
            return state.toSnapshot();
        }
    }

    public GridBotSnapshot pauseBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            if (state.status == BotStatus.RUNNING) {
                state.status = BotStatus.PAUSED;
                state.updatedAt = clock.instant();
                persistState(state, List.of());
            }
            return state.toSnapshot();
        }
    }

    public GridBotSnapshot stopBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            cancelPendingOrders(state);
            state.status = BotStatus.STOPPED;
            state.updatedAt = clock.instant();
            persistState(state, List.of());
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
        persistenceStore.deleteBot(botId);
    }

    public BotEngineStatusDto setKillSwitch(boolean active) {
        return setKillSwitch(
                active,
                "API_OPERATOR",
                active ? "Manual kill switch activated" : "Manual kill switch released"
        );
    }

    public BotEngineStatusDto setKillSwitch(boolean active, String actor, String reason) {
        String safeActor = isBlank(actor) ? "API_OPERATOR" : actor.trim();
        String safeReason = isBlank(reason)
                ? (active ? "Manual kill switch activated" : "Manual kill switch released")
                : reason.trim();
        Instant now = clock.instant();

        killSwitchActive.set(active);
        if (active) {
            circuitBreakerService.engageVenueKillSwitch(VENUE_BITGET, safeActor, safeReason);
            for (GridBotState state : bots.values()) {
                synchronized (state) {
                    if (state.status == BotStatus.RUNNING || state.status == BotStatus.PAUSED) {
                        cancelPendingOrders(state);
                        state.status = BotStatus.KILL_SWITCHED;
                        state.updatedAt = now;
                        persistState(state, List.of());
                    }
                }
            }
            log.warn("GLOBAL KILL SWITCH ACTIVATED by {} — all Bitget trading bots halted.", safeActor);
        } else {
            circuitBreakerService.releaseVenueKillSwitch(VENUE_BITGET, safeActor, safeReason);
            log.info("Kill switch released by {}.", safeActor);
        }

        BotEngineStateEntity engineState = new BotEngineStateEntity();
        engineState.setEngineKey(ENGINE_STATE_KEY);
        engineState.setKillSwitchActive(active);
        engineState.setKillSwitchActor(safeActor);
        engineState.setKillSwitchReason(safeReason);
        engineState.setUpdatedAt(now);
        persistenceStore.saveEngineState(engineState);

        return getStatus();
    }

    /**
     * Reconciles any open pending Bitget orders for the specified bot and persists updates.
     */
    public GridBotSnapshot reconcileBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            Instant now = clock.instant();
            rolloverDailyPnlIfNeeded(state, now);
            List<GridFillDto> newFills = new ArrayList<>();
            try {
                reconcilePendingOrders(state, buildCredentials(state), now, newFills);
                state.lastError = null;
                state.consecutiveTickFailures = 0;
                state.updatedAt = now;
                circuitBreakerService.recordSuccess(VENUE_BITGET);
                persistState(state, newFills);
            } catch (RuntimeException e) {
                recordTickFailure(state, e, now, newFills);
            }
            return state.toSnapshot();
        }
    }

    /**
     * Evaluates a single market price tick for a running Grid bot.
     * In PAPER mode, an optional simulatedPrice can be supplied for testing/backtesting.
     */
    public GridBotSnapshot evaluateTick(String botId, BigDecimal simulatedPrice) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            Instant now = clock.instant();
            if (state.status != BotStatus.RUNNING) {
                return state.toSnapshot();
            }
            if (isKillSwitchEngaged()) {
                cancelPendingOrders(state);
                state.status = BotStatus.KILL_SWITCHED;
                state.updatedAt = now;
                persistState(state, List.of());
                return state.toSnapshot();
            }
            if (!circuitBreakerService.isTradingAllowed(VENUE_BITGET, now)) {
                state.lastError = "Bitget circuit breaker OPEN; skipping tick until cooldown expires.";
                state.updatedAt = now;
                persistState(state, List.of());
                return state.toSnapshot();
            }

            if (simulatedPrice != null && simulatedPrice.compareTo(BigDecimal.ZERO) > 0 && state.mode == BotMode.LIVE) {
                throw new IllegalArgumentException("simulatedPrice is only permitted in PAPER mode.");
            }

            List<GridFillDto> newFills = new ArrayList<>();
            try {
                BigDecimal price;
                if (simulatedPrice != null && simulatedPrice.compareTo(BigDecimal.ZERO) > 0) {
                    price = simulatedPrice.setScale(4, RoundingMode.HALF_UP);
                } else if (state.mode == BotMode.LIVE) {
                    price = bitgetConnector.getLivePriceStrict(state.symbol);
                } else {
                    price = bitgetConnector.getPrice(state.symbol);
                }

                rolloverDailyPnlIfNeeded(state, now);
                state.lastPrice = price;
                state.lastTickAt = now;
                state.updatedAt = now;

                // Risk Guard 1: Stop-Loss
                if (state.stopLossPrice != null && price.compareTo(state.stopLossPrice) <= 0) {
                    cancelPendingOrders(state);
                    state.status = BotStatus.STOP_LOSS_TRIGGERED;
                    state.lastError = null;
                    state.consecutiveTickFailures = 0;
                    circuitBreakerService.recordSuccess(VENUE_BITGET);
                    persistState(state, newFills);
                    log.warn("Bot {} triggered Stop-Loss at {}", state.id, price);
                    return state.toSnapshot();
                }

                // Risk Guard 2: Take-Profit
                if (state.takeProfitPrice != null && price.compareTo(state.takeProfitPrice) >= 0) {
                    cancelPendingOrders(state);
                    state.status = BotStatus.TAKE_PROFIT_TRIGGERED;
                    state.lastError = null;
                    state.consecutiveTickFailures = 0;
                    circuitBreakerService.recordSuccess(VENUE_BITGET);
                    persistState(state, newFills);
                    log.info("Bot {} triggered Take-Profit at {}", state.id, price);
                    return state.toSnapshot();
                }

                ExchangeCredentialsEntity creds = buildCredentials(state);

                // Step A: Reconcile any resting Bitget orders before placing new ones
                reconcilePendingOrders(state, creds, now, newFills);

                // Step B: Evaluate BUY levels crossed downward (buy at level[i], arm SELL at level[i+1])
                for (int idx = 0; idx < state.levels.size(); idx++) {
                    MutableGridLevel level = state.levels.get(idx);
                    if (level.side == GridSide.BUY && !level.filled && level.pendingOrderId == null
                            && price.compareTo(level.price) <= 0) {
                        BigDecimal quoteCost = level.price.multiply(level.quantity).setScale(4, RoundingMode.HALF_UP);
                        if (state.quoteAvailable.compareTo(quoteCost) >= 0 && level.quantity.compareTo(BigDecimal.ZERO) > 0) {
                            ExchangeOrderResponseDto resp = submitGridOrder(state, OrderSide.BUY, level.quantity, level.price, creds);
                            if (resp.status() == ExchangeOrderStatus.FILLED) {
                                applyBuyFill(state, idx, level, level.price, level.quantity, resp.exchangeOrderId(), now, newFills);
                            } else {
                                level.pendingOrderId = resp.exchangeOrderId();
                                level.pendingOrderSide = GridSide.BUY;
                                level.lastOrderId = resp.exchangeOrderId();
                            }
                        }
                    }
                }

                // Step C: Evaluate SELL levels crossed upward (sell at level[i], re-arm BUY at level[i-1])
                for (int idx = 0; idx < state.levels.size(); idx++) {
                    MutableGridLevel level = state.levels.get(idx);
                    if (level.side == GridSide.SELL && !level.filled && level.pendingOrderId == null
                            && price.compareTo(level.price) >= 0) {
                        if (state.baseHeld.compareTo(level.quantity) >= 0 && level.quantity.compareTo(BigDecimal.ZERO) > 0) {
                            ExchangeOrderResponseDto resp = submitGridOrder(state, OrderSide.SELL, level.quantity, level.price, creds);
                            if (resp.status() == ExchangeOrderStatus.FILLED) {
                                applySellFill(state, idx, level, level.price, level.quantity, resp.exchangeOrderId(), now, newFills);
                            } else {
                                level.pendingOrderId = resp.exchangeOrderId();
                                level.pendingOrderSide = GridSide.SELL;
                                level.lastOrderId = resp.exchangeOrderId();
                            }
                        }
                    }
                }

                // Risk Guard 3: UTC Rolling Max Daily Loss
                if (state.maxDailyLossUsdt != null) {
                    BigDecimal dailyTotalPnl = state.dailyRealizedPnlUsdt.add(state.computeUnrealizedPnl());
                    if (dailyTotalPnl.compareTo(state.maxDailyLossUsdt.negate()) <= 0) {
                        cancelPendingOrders(state);
                        state.status = BotStatus.STOP_LOSS_TRIGGERED;
                        log.warn("Bot {} hit maxDailyLossUsdt ({} <= -{}) on UTC day {}",
                                state.id, dailyTotalPnl, state.maxDailyLossUsdt, state.dailyPnlDate);
                    }
                }

                state.lastError = null;
                state.consecutiveTickFailures = 0;
                circuitBreakerService.recordSuccess(VENUE_BITGET);
                persistState(state, newFills);
                return state.toSnapshot();
            } catch (RuntimeException e) {
                recordTickFailure(state, e, now, newFills);
                return state.toSnapshot();
            }
        }
    }

    @Scheduled(fixedDelayString = "${oenexa.bots.tick-interval-ms:5000}")
    public void scheduledTickAllRunningBots() {
        if (shuttingDown.get() || isKillSwitchEngaged()) {
            return;
        }
        Instant now = clock.instant();
        if (!circuitBreakerService.isTradingAllowed(VENUE_BITGET, now)) {
            return;
        }
        for (GridBotState state : bots.values()) {
            if (state.status == BotStatus.RUNNING) {
                evaluateTick(state.id, null);
            }
        }
    }

    private void reconcilePendingOrders(
            GridBotState state,
            ExchangeCredentialsEntity creds,
            Instant now,
            List<GridFillDto> newFills
    ) {
        for (int idx = 0; idx < state.levels.size(); idx++) {
            MutableGridLevel level = state.levels.get(idx);
            if (level.pendingOrderId == null) {
                continue;
            }
            String orderId = level.pendingOrderId;
            ExchangeOrderResponseDto statusResp = bitgetConnector.getOrderStatus(orderId, state.symbol, creds);
            if (statusResp.status() == ExchangeOrderStatus.FILLED) {
                BigDecimal fillPrice = statusResp.executedVwap().compareTo(BigDecimal.ZERO) > 0
                        ? statusResp.executedVwap().setScale(4, RoundingMode.HALF_UP)
                        : level.price;
                BigDecimal fillQty = statusResp.executedQuantity().compareTo(BigDecimal.ZERO) > 0
                        ? statusResp.executedQuantity().setScale(6, RoundingMode.DOWN)
                        : level.quantity;
                GridSide orderSide = level.pendingOrderSide != null ? level.pendingOrderSide : level.side;
                level.pendingOrderId = null;
                level.pendingOrderSide = null;
                if (orderSide == GridSide.BUY) {
                    applyBuyFill(state, idx, level, fillPrice, fillQty, orderId, now, newFills);
                } else {
                    applySellFill(state, idx, level, fillPrice, fillQty, orderId, now, newFills);
                }
            } else if (statusResp.status() == ExchangeOrderStatus.CANCELLED
                    || statusResp.status() == ExchangeOrderStatus.REJECTED
                    || statusResp.status() == ExchangeOrderStatus.EXPIRED) {
                level.pendingOrderId = null;
                level.pendingOrderSide = null;
            }
        }
    }

    private void applyBuyFill(
            GridBotState state,
            int idx,
            MutableGridLevel level,
            BigDecimal fillPrice,
            BigDecimal fillQty,
            String exchangeOrderId,
            Instant now,
            List<GridFillDto> newFills
    ) {
        BigDecimal quoteCost = fillPrice.multiply(fillQty).setScale(4, RoundingMode.HALF_UP);
        state.quoteAvailable = state.quoteAvailable.subtract(quoteCost).max(BigDecimal.ZERO);
        state.baseHeld = state.baseHeld.add(fillQty);
        state.costBasisUsdt = state.costBasisUsdt.add(quoteCost);

        level.filled = true;
        level.pendingOrderId = null;
        level.pendingOrderSide = null;
        level.lastOrderId = exchangeOrderId;
        level.lastFilledAt = now;

        if (idx + 1 < state.levels.size()) {
            MutableGridLevel upper = state.levels.get(idx + 1);
            if (upper.pendingOrderId == null) {
                upper.side = GridSide.SELL;
                upper.filled = false;
            }
        }

        GridFillDto fill = new GridFillDto(
                UUID.randomUUID().toString(),
                state.id,
                level.index,
                GridSide.BUY,
                fillPrice,
                fillQty,
                quoteCost,
                BigDecimal.ZERO,
                exchangeOrderId,
                now
        );
        state.recordFill(fill);
        newFills.add(fill);
    }

    private void applySellFill(
            GridBotState state,
            int idx,
            MutableGridLevel level,
            BigDecimal fillPrice,
            BigDecimal fillQty,
            String exchangeOrderId,
            Instant now,
            List<GridFillDto> newFills
    ) {
        BigDecimal quoteProceeds = fillPrice.multiply(fillQty).setScale(4, RoundingMode.HALF_UP);
        BigDecimal avgCostPerUnit = state.baseHeld.compareTo(BigDecimal.ZERO) > 0
                ? state.costBasisUsdt.divide(state.baseHeld, 6, RoundingMode.HALF_UP)
                : fillPrice.subtract(state.gridStep);
        BigDecimal soldCost = avgCostPerUnit.multiply(fillQty).setScale(4, RoundingMode.HALF_UP);
        BigDecimal profit = quoteProceeds.subtract(soldCost).setScale(4, RoundingMode.HALF_UP);

        state.baseHeld = state.baseHeld.subtract(fillQty).max(BigDecimal.ZERO);
        state.costBasisUsdt = state.costBasisUsdt.subtract(soldCost).max(BigDecimal.ZERO);
        state.quoteAvailable = state.quoteAvailable.add(quoteProceeds);
        state.realizedPnlUsdt = state.realizedPnlUsdt.add(profit);
        state.dailyRealizedPnlUsdt = state.dailyRealizedPnlUsdt.add(profit);

        level.filled = true;
        level.pendingOrderId = null;
        level.pendingOrderSide = null;
        level.lastOrderId = exchangeOrderId;
        level.lastFilledAt = now;

        if (idx - 1 >= 0) {
            MutableGridLevel lower = state.levels.get(idx - 1);
            if (lower.pendingOrderId == null) {
                lower.side = GridSide.BUY;
                lower.filled = false;
            }
        }

        GridFillDto fill = new GridFillDto(
                UUID.randomUUID().toString(),
                state.id,
                level.index,
                GridSide.SELL,
                fillPrice,
                fillQty,
                quoteProceeds,
                profit,
                exchangeOrderId,
                now
        );
        state.recordFill(fill);
        newFills.add(fill);
    }

    private void cancelPendingOrders(GridBotState state) {
        ExchangeCredentialsEntity creds = buildCredentials(state);
        for (MutableGridLevel level : state.levels) {
            if (level.pendingOrderId != null) {
                String orderId = level.pendingOrderId;
                try {
                    bitgetConnector.cancelOrder(orderId, state.symbol, creds);
                } catch (RuntimeException e) {
                    log.warn("Best-effort cancel failed for bot {} order {}: {}", state.id, orderId, e.getMessage());
                }
                level.pendingOrderId = null;
                level.pendingOrderSide = null;
            }
        }
    }

    private void recordTickFailure(GridBotState state, RuntimeException e, Instant now, List<GridFillDto> newFills) {
        String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        state.consecutiveTickFailures++;
        state.lastError = message.length() > 500 ? message.substring(0, 500) : message;
        state.updatedAt = now;
        circuitBreakerService.recordFailure(VENUE_BITGET, state.lastError, now);
        persistState(state, newFills);
        log.warn("Bitget tick failure #{} for bot {}: {}", state.consecutiveTickFailures, state.id, state.lastError);
    }

    private void rolloverDailyPnlIfNeeded(GridBotState state, Instant now) {
        String todayUtc = utcDateString(now);
        if (!todayUtc.equals(state.dailyPnlDate)) {
            state.dailyPnlDate = todayUtc;
            state.dailyRealizedPnlUsdt = BigDecimal.ZERO;
        }
    }

    private boolean isKillSwitchEngaged() {
        return killSwitchActive.get() || circuitBreakerService.getVenueMetrics(VENUE_BITGET, clock.instant()).killSwitchActive();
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

    private ExchangeCredentialsEntity buildCredentials(GridBotState state) {
        ExchangeCredentialsEntity creds = new ExchangeCredentialsEntity();
        creds.setExchangeId(ExchangeId.BITGET);
        creds.setIsTestnet(state.mode == BotMode.PAPER);
        return creds;
    }

    private void persistState(GridBotState state, List<GridFillDto> newFills) {
        GridBotEntity botEntity = state.toBotEntity();
        List<GridBotLevelEntity> levelEntities = state.toLevelEntities();
        List<GridBotFillEntity> fillEntities = newFills.stream()
                .map(GridBotState::toFillEntity)
                .toList();
        persistenceStore.saveBot(botEntity, levelEntities, fillEntities);
    }

    private GridBotState requireBot(String botId) {
        GridBotState state = bots.get(botId);
        if (state == null) {
            throw new IllegalArgumentException("Trading bot '" + botId + "' not found.");
        }
        return state;
    }

    private static String utcDateString(Instant instant) {
        return LocalDate.ofInstant(instant, ZoneOffset.UTC).toString();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String normalizeSymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("symbol is required (e.g., BTC-USDT).");
        }
        String clean = symbol.trim().toUpperCase(Locale.ROOT).replace("_", "-").replace("/", "-");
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
        String pendingOrderId;
        GridSide pendingOrderSide;
        String lastOrderId;
        Instant lastFilledAt;

        MutableGridLevel(int index, BigDecimal price, GridSide side, BigDecimal quantity) {
            this.index = index;
            this.price = price;
            this.side = side;
            this.quantity = quantity;
        }

        GridLevelDto toDto() {
            return new GridLevelDto(index, price, side, quantity, filled, pendingOrderId, pendingOrderSide, lastOrderId, lastFilledAt);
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
        BigDecimal dailyRealizedPnlUsdt = BigDecimal.ZERO;
        String dailyPnlDate;
        int totalFills = 0;
        Instant lastTickAt;
        String lastError;
        int consecutiveTickFailures = 0;
        final List<MutableGridLevel> levels;
        final List<GridFillDto> recentFills = new ArrayList<>();
        final Instant createdAt;
        Instant updatedAt;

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

        static GridBotState fromEntities(PersistedGridBot persisted) {
            GridBotEntity e = persisted.bot();
            List<MutableGridLevel> restoredLevels = new ArrayList<>();
            for (GridBotLevelEntity le : persisted.levels()) {
                MutableGridLevel level = new MutableGridLevel(
                        le.getLevelIndex(),
                        le.getPrice().setScale(4, RoundingMode.HALF_UP),
                        GridSide.valueOf(le.getSide()),
                        le.getQuantity().setScale(6, RoundingMode.DOWN)
                );
                level.filled = le.isFilled();
                level.pendingOrderId = le.getPendingOrderId();
                level.pendingOrderSide = le.getPendingOrderSide() != null ? GridSide.valueOf(le.getPendingOrderSide()) : null;
                level.lastOrderId = le.getLastOrderId();
                level.lastFilledAt = le.getLastFilledAt();
                restoredLevels.add(level);
            }

            GridBotState state = new GridBotState(
                    e.getId(),
                    e.getName(),
                    e.getSymbol(),
                    BotMode.valueOf(e.getMode()),
                    e.getLowerPrice().setScale(4, RoundingMode.HALF_UP),
                    e.getUpperPrice().setScale(4, RoundingMode.HALF_UP),
                    e.getGridCount(),
                    e.getGridStep().setScale(4, RoundingMode.HALF_UP),
                    e.getTotalInvestmentUsdt().setScale(2, RoundingMode.HALF_UP),
                    e.getStopLossPrice() != null ? e.getStopLossPrice().setScale(4, RoundingMode.HALF_UP) : null,
                    e.getTakeProfitPrice() != null ? e.getTakeProfitPrice().setScale(4, RoundingMode.HALF_UP) : null,
                    e.getMaxDailyLossUsdt() != null ? e.getMaxDailyLossUsdt().setScale(2, RoundingMode.HALF_UP) : null,
                    e.getLastPrice() != null ? e.getLastPrice().setScale(4, RoundingMode.HALF_UP) : null,
                    e.getDailyPnlDate(),
                    e.getCreatedAt(),
                    restoredLevels
            );
            state.status = BotStatus.valueOf(e.getStatus());
            state.baseHeld = e.getBaseHeld();
            state.costBasisUsdt = e.getCostBasisUsdt();
            state.quoteAvailable = e.getQuoteAvailable();
            state.realizedPnlUsdt = e.getRealizedPnlUsdt();
            state.dailyRealizedPnlUsdt = e.getDailyRealizedPnlUsdt();
            state.totalFills = e.getTotalFills();
            state.lastTickAt = e.getLastTickAt();
            state.lastError = e.getLastError();
            state.consecutiveTickFailures = e.getConsecutiveTickFailures();
            state.updatedAt = e.getUpdatedAt();

            for (GridBotFillEntity fe : persisted.recentFills()) {
                state.recentFills.add(new GridFillDto(
                        fe.getId(),
                        fe.getBotId(),
                        fe.getGridIndex(),
                        GridSide.valueOf(fe.getSide()),
                        fe.getPrice().setScale(4, RoundingMode.HALF_UP),
                        fe.getQuantity().setScale(6, RoundingMode.HALF_UP),
                        fe.getQuoteValueUsdt().setScale(4, RoundingMode.HALF_UP),
                        fe.getRealizedProfitUsdt().setScale(4, RoundingMode.HALF_UP),
                        fe.getExchangeOrderId(),
                        fe.getExecutedAt()
                ));
            }
            return state;
        }

        GridBotEntity toBotEntity() {
            GridBotEntity e = new GridBotEntity();
            e.setId(id);
            e.setName(name);
            e.setExchangeId(VENUE_BITGET);
            e.setSymbol(symbol);
            e.setMode(mode.name());
            e.setStatus(status.name());
            e.setLowerPrice(lowerPrice);
            e.setUpperPrice(upperPrice);
            e.setGridCount(gridCount);
            e.setGridStep(gridStep);
            e.setTotalInvestmentUsdt(totalInvestmentUsdt);
            e.setStopLossPrice(stopLossPrice);
            e.setTakeProfitPrice(takeProfitPrice);
            e.setMaxDailyLossUsdt(maxDailyLossUsdt);
            e.setLastPrice(lastPrice);
            e.setBaseHeld(baseHeld);
            e.setCostBasisUsdt(costBasisUsdt);
            e.setQuoteAvailable(quoteAvailable);
            e.setRealizedPnlUsdt(realizedPnlUsdt);
            e.setDailyRealizedPnlUsdt(dailyRealizedPnlUsdt);
            e.setDailyPnlDate(dailyPnlDate);
            e.setTotalFills(totalFills);
            e.setLastTickAt(lastTickAt);
            e.setLastError(lastError);
            e.setConsecutiveTickFailures(consecutiveTickFailures);
            e.setCreatedAt(createdAt);
            e.setUpdatedAt(updatedAt);
            return e;
        }

        List<GridBotLevelEntity> toLevelEntities() {
            List<GridBotLevelEntity> entities = new ArrayList<>(levels.size());
            for (MutableGridLevel l : levels) {
                GridBotLevelEntity le = new GridBotLevelEntity();
                le.setId(id + "_" + l.index);
                le.setBotId(id);
                le.setLevelIndex(l.index);
                le.setPrice(l.price);
                le.setSide(l.side.name());
                le.setQuantity(l.quantity);
                le.setFilled(l.filled);
                le.setPendingOrderId(l.pendingOrderId);
                le.setPendingOrderSide(l.pendingOrderSide != null ? l.pendingOrderSide.name() : null);
                le.setLastOrderId(l.lastOrderId);
                le.setLastFilledAt(l.lastFilledAt);
                entities.add(le);
            }
            return entities;
        }

        static GridBotFillEntity toFillEntity(GridFillDto fill) {
            GridBotFillEntity fe = new GridBotFillEntity();
            fe.setId(fill.id());
            fe.setBotId(fill.botId());
            fe.setGridIndex(fill.gridIndex());
            fe.setSide(fill.side().name());
            fe.setPrice(fill.price());
            fe.setQuantity(fill.quantity());
            fe.setQuoteValueUsdt(fill.quoteValueUsdt());
            fe.setRealizedProfitUsdt(fill.realizedProfitUsdt());
            fe.setExchangeOrderId(fill.exchangeOrderId());
            fe.setExecutedAt(fill.executedAt());
            return fe;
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
                    VENUE_BITGET,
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
}
