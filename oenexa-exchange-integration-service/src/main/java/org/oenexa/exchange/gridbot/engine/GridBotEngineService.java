package org.oenexa.exchange.gridbot.engine;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.venue.BitgetConnector;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.gridbot.dto.BotEngineStatusDto;
import org.oenexa.exchange.gridbot.dto.CreateGridBotRequest;
import org.oenexa.exchange.gridbot.dto.GridBotSnapshot;
import org.oenexa.exchange.gridbot.dto.GridFillDto;
import org.oenexa.exchange.gridbot.entity.BotEngineStateEntity;
import org.oenexa.exchange.gridbot.entity.GridBotEntity;
import org.oenexa.exchange.gridbot.entity.GridBotFillEntity;
import org.oenexa.exchange.gridbot.entity.GridBotLevelEntity;
import org.oenexa.exchange.gridbot.model.BotMode;
import org.oenexa.exchange.gridbot.model.BotStatus;
import org.oenexa.exchange.gridbot.persistence.GridBotPersistenceStore;
import org.oenexa.exchange.gridbot.persistence.GridBotPersistenceStore.PersistedGridBot;
import org.oenexa.exchange.gridbot.persistence.GridBotStateMapper;
import org.oenexa.exchange.resilience.model.KillSwitchAuditEntry;
import org.oenexa.exchange.resilience.model.VenueCircuitMetrics;
import org.oenexa.exchange.resilience.service.ExchangeCircuitBreakerAndKillSwitchService;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 24/7 Self-Hosted Spot Grid Trading Bot Engine for Bitget.
 *
 * <p>Orchestrates bot lifecycle, startup recovery, scheduled market ticks, risk guards,
 * circuit-breaker integration, and persistence delegation while delegating validation,
 * order reconciliation, and entity mapping to dedicated collaborators.
 */
@Service
public class GridBotEngineService {

    private static final Logger log = LoggerFactory.getLogger(GridBotEngineService.class);
    public static final String ENGINE_STATE_KEY = "BITGET_GRID";
    public static final String VENUE_BITGET = ExchangeId.BITGET.name();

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
    private final GridBotStateMapper stateMapper;
    private final GridBotValidator validator;
    private final GridBotOrderReconciler orderReconciler;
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
        this.stateMapper = new GridBotStateMapper();
        this.validator = new GridBotValidator();
        this.orderReconciler = new GridBotOrderReconciler(bitgetConnector);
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
            GridBotState state = stateMapper.fromEntities(persisted);
            boolean modified = false;
            if (killSwitchActive.get() && (state.getStatus() == BotStatus.RUNNING || state.getStatus() == BotStatus.PAUSED)) {
                state.setStatus(BotStatus.KILL_SWITCHED);
                state.setUpdatedAt(now);
                modified = true;
            } else if (state.getStatus() == BotStatus.RUNNING
                    && state.getMode() == BotMode.LIVE
                    && !bitgetConnector.isLiveTradingEnabled()) {
                state.setStatus(BotStatus.PAUSED);
                state.setLastError("LIVE mode fail-closed on restart: Bitget live trading is disabled.");
                state.setUpdatedAt(now);
                modified = true;
            }
            if (state.getStatus() == BotStatus.RUNNING) {
                recoveredRunning++;
            }
            bots.put(state.getId(), state);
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
                if (state.getStatus() == BotStatus.RUNNING) {
                    running++;
                }
                totalPnl = totalPnl.add(state.getRealizedPnlUsdt());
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
                out.add(state.toSnapshot(VENUE_BITGET));
            }
        }
        out.sort(Comparator.comparing(GridBotSnapshot::createdAt).reversed());
        return out;
    }

    public GridBotSnapshot getBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            return state.toSnapshot(VENUE_BITGET);
        }
    }

    public GridBotSnapshot createBot(CreateGridBotRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Bot configuration payload is required.");
        }
        if (isKillSwitchEngaged()) {
            throw new IllegalStateException("Global Kill Switch is active. Disarm Kill Switch before creating bots.");
        }

        String symbol = validator.normalizeSymbol(req.symbol());
        BotMode mode = req.mode() != null ? req.mode() : BotMode.PAPER;
        int gridCount = validator.validateRequest(
                req, mode, bitgetConnector.isLiveTradingEnabled(),
                minGrids, maxGrids, minInvestment, maxInvestment
        );

        BigDecimal currentPrice = mode == BotMode.LIVE
                ? bitgetConnector.getLivePriceStrict(symbol)
                : bitgetConnector.getPrice(symbol);
        BigDecimal gridStep = req.upperPrice().subtract(req.lowerPrice())
                .divide(BigDecimal.valueOf(gridCount - 1L), 6, RoundingMode.HALF_UP);
        List<MutableGridLevel> levels = validator.buildLevels(
                req.lowerPrice(), gridStep, gridCount, req.totalInvestmentUsdt(), currentPrice
        );

        String id = "bot_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String name = (req.name() != null && !req.name().isBlank())
                ? req.name().trim().substring(0, Math.min(64, req.name().trim().length()))
                : symbol + " Spot Grid (" + mode.name() + ")";
        Instant now = clock.instant();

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
                utcDateString(now),
                now,
                levels
        );

        bots.put(id, state);
        persistState(state, List.of());
        return state.toSnapshot(VENUE_BITGET);
    }

    public GridBotSnapshot startBot(String botId) {
        if (isKillSwitchEngaged()) {
            throw new IllegalStateException("Global Kill Switch is active. Disarm before starting bots.");
        }
        GridBotState state = requireBot(botId);
        synchronized (state) {
            if (state.getMode() == BotMode.LIVE && !bitgetConnector.isLiveTradingEnabled()) {
                throw new IllegalStateException("LIVE mode is fail-closed; Bitget live credentials are not enabled.");
            }
            state.setStatus(BotStatus.RUNNING);
            state.setLastError(null);
            state.setUpdatedAt(clock.instant());
            persistState(state, List.of());
            return state.toSnapshot(VENUE_BITGET);
        }
    }

    public GridBotSnapshot pauseBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            if (state.getStatus() == BotStatus.RUNNING) {
                state.setStatus(BotStatus.PAUSED);
                state.setUpdatedAt(clock.instant());
                persistState(state, List.of());
            }
            return state.toSnapshot(VENUE_BITGET);
        }
    }

    public GridBotSnapshot stopBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            orderReconciler.cancelPendingOrders(state);
            state.setStatus(BotStatus.STOPPED);
            state.setUpdatedAt(clock.instant());
            persistState(state, List.of());
            return state.toSnapshot(VENUE_BITGET);
        }
    }

    public void deleteBot(String botId) {
        GridBotState state = requireBot(botId);
        synchronized (state) {
            if (state.getStatus() == BotStatus.RUNNING) {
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
                    if (state.getStatus() == BotStatus.RUNNING || state.getStatus() == BotStatus.PAUSED) {
                        orderReconciler.cancelPendingOrders(state);
                        state.setStatus(BotStatus.KILL_SWITCHED);
                        state.setUpdatedAt(now);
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
                orderReconciler.reconcilePendingOrders(state, orderReconciler.buildCredentials(state), now, newFills);
                state.setLastError(null);
                state.setConsecutiveTickFailures(0);
                state.setUpdatedAt(now);
                circuitBreakerService.recordSuccess(VENUE_BITGET);
                persistState(state, newFills);
            } catch (RuntimeException e) {
                recordTickFailure(state, e, now, newFills);
            }
            return state.toSnapshot(VENUE_BITGET);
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
            if (state.getStatus() != BotStatus.RUNNING) {
                return state.toSnapshot(VENUE_BITGET);
            }
            if (isKillSwitchEngaged()) {
                orderReconciler.cancelPendingOrders(state);
                state.setStatus(BotStatus.KILL_SWITCHED);
                state.setUpdatedAt(now);
                persistState(state, List.of());
                return state.toSnapshot(VENUE_BITGET);
            }
            if (!circuitBreakerService.isTradingAllowed(VENUE_BITGET, now)) {
                state.setLastError("Bitget circuit breaker OPEN; skipping tick until cooldown expires.");
                state.setUpdatedAt(now);
                persistState(state, List.of());
                return state.toSnapshot(VENUE_BITGET);
            }

            if (simulatedPrice != null && simulatedPrice.compareTo(BigDecimal.ZERO) > 0 && state.getMode() == BotMode.LIVE) {
                throw new IllegalArgumentException("simulatedPrice is only permitted in PAPER mode.");
            }

            List<GridFillDto> newFills = new ArrayList<>();
            try {
                BigDecimal price = resolveTickPrice(state, simulatedPrice);
                rolloverDailyPnlIfNeeded(state, now);
                state.setLastPrice(price);
                state.setLastTickAt(now);
                state.setUpdatedAt(now);

                // Risk Guard 1: Stop-Loss
                if (state.getStopLossPrice() != null && price.compareTo(state.getStopLossPrice()) <= 0) {
                    orderReconciler.cancelPendingOrders(state);
                    state.setStatus(BotStatus.STOP_LOSS_TRIGGERED);
                    state.setLastError(null);
                    state.setConsecutiveTickFailures(0);
                    circuitBreakerService.recordSuccess(VENUE_BITGET);
                    persistState(state, newFills);
                    log.warn("Bot {} triggered Stop-Loss at {}", state.getId(), price);
                    return state.toSnapshot(VENUE_BITGET);
                }

                // Risk Guard 2: Take-Profit
                if (state.getTakeProfitPrice() != null && price.compareTo(state.getTakeProfitPrice()) >= 0) {
                    orderReconciler.cancelPendingOrders(state);
                    state.setStatus(BotStatus.TAKE_PROFIT_TRIGGERED);
                    state.setLastError(null);
                    state.setConsecutiveTickFailures(0);
                    circuitBreakerService.recordSuccess(VENUE_BITGET);
                    persistState(state, newFills);
                    log.info("Bot {} triggered Take-Profit at {}", state.getId(), price);
                    return state.toSnapshot(VENUE_BITGET);
                }

                ExchangeCredentialsEntity creds = orderReconciler.buildCredentials(state);
                orderReconciler.reconcilePendingOrders(state, creds, now, newFills);
                orderReconciler.evaluateGridCrossings(state, price, creds, now, newFills);

                // Risk Guard 3: UTC Rolling Max Daily Loss
                if (state.getMaxDailyLossUsdt() != null) {
                    BigDecimal dailyTotalPnl = state.getDailyRealizedPnlUsdt().add(state.computeUnrealizedPnl());
                    if (dailyTotalPnl.compareTo(state.getMaxDailyLossUsdt().negate()) <= 0) {
                        orderReconciler.cancelPendingOrders(state);
                        state.setStatus(BotStatus.STOP_LOSS_TRIGGERED);
                        log.warn("Bot {} hit maxDailyLossUsdt ({} <= -{}) on UTC day {}",
                                state.getId(), dailyTotalPnl, state.getMaxDailyLossUsdt(), state.getDailyPnlDate());
                    }
                }

                state.setLastError(null);
                state.setConsecutiveTickFailures(0);
                circuitBreakerService.recordSuccess(VENUE_BITGET);
                persistState(state, newFills);
                return state.toSnapshot(VENUE_BITGET);
            } catch (RuntimeException e) {
                recordTickFailure(state, e, now, newFills);
                return state.toSnapshot(VENUE_BITGET);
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
            if (state.getStatus() == BotStatus.RUNNING) {
                evaluateTick(state.getId(), null);
            }
        }
    }

    private BigDecimal resolveTickPrice(GridBotState state, BigDecimal simulatedPrice) {
        if (simulatedPrice != null && simulatedPrice.compareTo(BigDecimal.ZERO) > 0) {
            return simulatedPrice.setScale(4, RoundingMode.HALF_UP);
        }
        if (state.getMode() == BotMode.LIVE) {
            return bitgetConnector.getLivePriceStrict(state.getSymbol());
        }
        return bitgetConnector.getPrice(state.getSymbol());
    }

    private void recordTickFailure(GridBotState state, RuntimeException e, Instant now, List<GridFillDto> newFills) {
        String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        state.setConsecutiveTickFailures(state.getConsecutiveTickFailures() + 1);
        state.setLastError(message.length() > 500 ? message.substring(0, 500) : message);
        state.setUpdatedAt(now);
        circuitBreakerService.recordFailure(VENUE_BITGET, state.getLastError(), now);
        persistState(state, newFills);
        log.warn("Bitget tick failure #{} for bot {}: {}", state.getConsecutiveTickFailures(), state.getId(), state.getLastError());
    }

    private void rolloverDailyPnlIfNeeded(GridBotState state, Instant now) {
        String todayUtc = utcDateString(now);
        if (!todayUtc.equals(state.getDailyPnlDate())) {
            state.setDailyPnlDate(todayUtc);
            state.setDailyRealizedPnlUsdt(BigDecimal.ZERO);
        }
    }

    private boolean isKillSwitchEngaged() {
        return killSwitchActive.get() || circuitBreakerService.getVenueMetrics(VENUE_BITGET, clock.instant()).killSwitchActive();
    }

    private void persistState(GridBotState state, List<GridFillDto> newFills) {
        GridBotEntity botEntity = stateMapper.toBotEntity(state, VENUE_BITGET);
        List<GridBotLevelEntity> levelEntities = stateMapper.toLevelEntities(state);
        List<GridBotFillEntity> fillEntities = newFills.stream()
                .map(stateMapper::toFillEntity)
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
}
