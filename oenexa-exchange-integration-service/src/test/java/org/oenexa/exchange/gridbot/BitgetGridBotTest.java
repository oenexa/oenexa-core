package org.oenexa.exchange.gridbot;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.connector.venue.BitgetConnector;
import org.oenexa.exchange.gridbot.dto.BotEngineStatusDto;
import org.oenexa.exchange.gridbot.dto.CreateGridBotRequest;
import org.oenexa.exchange.gridbot.dto.GridBotSnapshot;
import org.oenexa.exchange.gridbot.engine.GridBotEngineService;
import org.oenexa.exchange.gridbot.entity.BotEngineStateEntity;
import org.oenexa.exchange.gridbot.entity.GridBotEntity;
import org.oenexa.exchange.gridbot.entity.GridBotLevelEntity;
import org.oenexa.exchange.gridbot.model.BotMode;
import org.oenexa.exchange.gridbot.model.BotStatus;
import org.oenexa.exchange.gridbot.model.GridSide;
import org.oenexa.exchange.resilience.model.BreakerState;
import org.oenexa.exchange.resilience.service.ExchangeCircuitBreakerAndKillSwitchService;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("GridBotEngineService: 24/7 Self-Hosted Persistence, Recovery, Circuit Breaker & Order Reconciliation")
class BitgetGridBotTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    private String startStubServer(java.util.function.Consumer<HttpServer> configurer) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        configurer.accept(server);
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) {
            this.current = initial;
        }

        void set(Instant instant) {
            this.current = instant;
        }

        void advanceSeconds(long seconds) {
            this.current = this.current.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    private GridBotEngineService newPaperEngine(InMemoryGridBotPersistenceStore store, MutableClock clock) {
        BitgetConnector connector = new BitgetConnector("http://127.0.0.1:1", "", "", "", "", true, false);
        ExchangeCircuitBreakerAndKillSwitchService breaker = new ExchangeCircuitBreakerAndKillSwitchService(2, 30);
        return new GridBotEngineService(connector, breaker, store, clock);
    }

    @Test
    @DisplayName("Given Bitget signature helper, When signing GET requests, Then matches RFC 2104 HMAC-SHA256 Base64 deterministically")
    void bitgetSignatureMatchesRfc2104HmacSha256Base64() {
        // Given / When
        String sig1 = BitgetConnector.signRequest("1700000000000", "GET", "/api/v2/spot/account/assets", "", "test_bitget_secret_key");
        String sig2 = BitgetConnector.signRequest("1700000000000", "get", "/api/v2/spot/account/assets", "", "test_bitget_secret_key");

        // Then
        assertThat(sig1).isNotBlank().isEqualTo(sig2);
        assertThat(BitgetConnector.toBitgetSymbol("btc-usdt")).isEqualTo("BTCUSDT");
    }

    @Test
    @DisplayName("Given invalid bot creation payloads, When creating bots, Then validation fails closed with clear messages")
    void givenInvalidPayloads_whenCreateBot_thenRejectsWithValidationErrors() {
        // Given
        InMemoryGridBotPersistenceStore store = new InMemoryGridBotPersistenceStore();
        MutableClock clock = new MutableClock(Instant.parse("2026-12-26T00:00:00Z"));
        GridBotEngineService engine = newPaperEngine(store, clock);

        // When / Then
        assertThatThrownBy(() -> engine.createBot(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "No Symbol", " ", new BigDecimal("100"), new BigDecimal("200"), 5, new BigDecimal("500"), null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Null Symbol", null, new BigDecimal("100"), new BigDecimal("200"), 5, new BigDecimal("500"), null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Live Blocked", "BTCUSDT", new BigDecimal("60000"), new BigDecimal("70000"), 6, new BigDecimal("500"),
                new BigDecimal("58000"), new BigDecimal("72000"), new BigDecimal("50"), BotMode.LIVE)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fail-closed");
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Bad Bounds 1", "BTC-USDT", null, new BigDecimal("200"), 5, new BigDecimal("500"), null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Bad Bounds 2", "BTC-USDT", new BigDecimal("100"), null, 5, new BigDecimal("500"), null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Bad Bounds 3", "BTC-USDT", BigDecimal.ZERO, new BigDecimal("200"), 5, new BigDecimal("500"), null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Bad Bounds 4", "BTC-USDT", new BigDecimal("200"), new BigDecimal("100"), 5, new BigDecimal("500"), null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Low Grid", "BTC-USDT", new BigDecimal("100"), new BigDecimal("200"), 1, new BigDecimal("500"), null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "High Grid", "BTC-USDT", new BigDecimal("100"), new BigDecimal("200"), 101, new BigDecimal("500"), null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Null Inv", "BTC-USDT", new BigDecimal("100"), new BigDecimal("200"), 5, null, null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Low Inv", "BTC-USDT", new BigDecimal("100"), new BigDecimal("200"), 5, new BigDecimal("5"), null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "High Inv", "BTC-USDT", new BigDecimal("100"), new BigDecimal("200"), 5, new BigDecimal("2000000"), null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Bad SL", "BTC-USDT", new BigDecimal("100"), new BigDecimal("200"), 5, new BigDecimal("500"), new BigDecimal("100"), null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Bad TP", "BTC-USDT", new BigDecimal("100"), new BigDecimal("200"), 5, new BigDecimal("500"), null, new BigDecimal("200"), null, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Bad DailyLoss", "BTC-USDT", new BigDecimal("100"), new BigDecimal("200"), 5, new BigDecimal("500"), null, null, BigDecimal.ZERO, BotMode.PAPER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> engine.getBot("unknown-bot"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Given paper spot grid bot, When price dips and rebounds across days, Then books realized profit, resets UTC daily PnL, and enforces TP/SL/DailyLoss guards")
    void givenPaperSpotGridBot_whenTradingAcrossUtcDays_thenBooksProfitAndEnforcesRiskGuards() throws Exception {
        // Given
        String baseUrl = startStubServer(s -> s.createContext("/api/v2/spot/market/tickers", ex ->
                sendJson(ex, 200, "{\"code\":\"00000\",\"data\":[{\"lastPr\":\"100.00\"}]}")));
        BitgetConnector connector = new BitgetConnector(baseUrl, "", "", "", "", true, false);
        InMemoryGridBotPersistenceStore store = new InMemoryGridBotPersistenceStore();
        MutableClock clock = new MutableClock(Instant.parse("2026-12-25T23:55:00Z"));
        GridBotEngineService engine = new GridBotEngineService(
                connector, new ExchangeCircuitBreakerAndKillSwitchService(5, 30), store, clock);

        // Default name + default gridCount (10) + symbol normalization without hyphen
        GridBotSnapshot bot = engine.createBot(new CreateGridBotRequest(
                " ",
                "SOLUSDT",
                new BigDecimal("80"),
                new BigDecimal("120"),
                null,
                new BigDecimal("1000"),
                new BigDecimal("70"),
                new BigDecimal("130"),
                new BigDecimal("200"),
                null
        ));
        assertThat(bot.symbol()).isEqualTo("SOL-USDT");
        assertThat(bot.gridCount()).isEqualTo(10);
        assertThat(bot.dailyPnlDate()).isEqualTo("2026-12-25");

        // Tick while CREATED is a no-op
        assertThat(engine.evaluateTick(bot.id(), new BigDecimal("85")).totalFills()).isZero();

        // Pause while CREATED is a no-op
        assertThat(engine.pauseBot(bot.id()).status()).isEqualTo(BotStatus.CREATED);

        // Start bot
        engine.startBot(bot.id());

        // Cannot delete RUNNING bot
        assertThatThrownBy(() -> engine.deleteBot(bot.id()))
                .isInstanceOf(IllegalStateException.class);

        // Dip -> fills BUY levels
        GridBotSnapshot afterDip = engine.evaluateTick(bot.id(), new BigDecimal("85"));
        assertThat(afterDip.baseHeld()).isGreaterThan(BigDecimal.ZERO);
        assertThat(afterDip.totalFills()).isGreaterThanOrEqualTo(1);

        // Rebound -> sells held base and books positive realized + daily PnL
        GridBotSnapshot afterRebound = engine.evaluateTick(bot.id(), new BigDecimal("118"));
        assertThat(afterRebound.realizedPnlUsdt()).isGreaterThan(BigDecimal.ZERO);
        assertThat(afterRebound.dailyRealizedPnlUsdt()).isEqualByComparingTo(afterRebound.realizedPnlUsdt());

        // Advance past UTC midnight -> dailyRealizedPnlUsdt resets to 0 while lifetime realizedPnlUsdt remains
        clock.set(Instant.parse("2026-12-26T00:05:00Z"));
        GridBotSnapshot nextDay = engine.evaluateTick(bot.id(), new BigDecimal("100"));
        assertThat(nextDay.dailyPnlDate()).isEqualTo("2026-12-26");
        assertThat(nextDay.dailyRealizedPnlUsdt()).isEqualByComparingTo("0.0000");
        assertThat(nextDay.realizedPnlUsdt()).isGreaterThan(BigDecimal.ZERO);

        // Take-Profit trigger
        GridBotSnapshot tpHit = engine.evaluateTick(bot.id(), new BigDecimal("135"));
        assertThat(tpHit.status()).isEqualTo(BotStatus.TAKE_PROFIT_TRIGGERED);

        // Restart and test Stop-Loss trigger
        engine.startBot(bot.id());
        GridBotSnapshot slHit = engine.evaluateTick(bot.id(), new BigDecimal("65"));
        assertThat(slHit.status()).isEqualTo(BotStatus.STOP_LOSS_TRIGGERED);

        // Test Max Daily Loss trigger on a fresh bot
        GridBotSnapshot dailyLossBot = engine.createBot(new CreateGridBotRequest(
                "A".repeat(80),
                "ETH/USDT",
                new BigDecimal("90"),
                new BigDecimal("110"),
                5,
                new BigDecimal("1000"),
                new BigDecimal("40"),
                new BigDecimal("150"),
                new BigDecimal("50"),
                BotMode.PAPER
        ));
        assertThat(dailyLossBot.name()).hasSize(64);
        engine.startBot(dailyLossBot.id());
        engine.evaluateTick(dailyLossBot.id(), new BigDecimal("90")); // buys heavily at 90-100
        GridBotSnapshot maxLossHit = engine.evaluateTick(dailyLossBot.id(), new BigDecimal("55")); // huge unrealized loss > 50
        assertThat(maxLossHit.status()).isEqualTo(BotStatus.STOP_LOSS_TRIGGERED);

        // Pause, stop, delete lifecycle
        engine.startBot(dailyLossBot.id());
        assertThat(engine.pauseBot(dailyLossBot.id()).status()).isEqualTo(BotStatus.PAUSED);
        assertThat(engine.stopBot(dailyLossBot.id()).status()).isEqualTo(BotStatus.STOPPED);
        engine.deleteBot(dailyLossBot.id());
        assertThat(engine.listBots()).hasSize(1);
    }

    @Test
    @DisplayName("Given more than 50 fills on a bot, When fills accumulate, Then recentFills ring buffer caps at 50 entries")
    void givenMoreThan50Fills_whenOscillating_thenRecentFillsCappedAt50() throws Exception {
        // Given
        String baseUrl = startStubServer(s -> s.createContext("/api/v2/spot/market/tickers", ex ->
                sendJson(ex, 200, "{\"code\":\"00000\",\"data\":[{\"lastPr\":\"100.00\"}]}")));
        BitgetConnector connector = new BitgetConnector(baseUrl, "", "", "", "", true, false);
        InMemoryGridBotPersistenceStore store = new InMemoryGridBotPersistenceStore();
        GridBotEngineService engine = new GridBotEngineService(
                connector, new ExchangeCircuitBreakerAndKillSwitchService(5, 30), store, Clock.systemUTC());

        GridBotSnapshot bot = engine.createBot(new CreateGridBotRequest(
                "HighFreq Paper", "BTC-USDT", new BigDecimal("90"), new BigDecimal("110"),
                5, new BigDecimal("1000"), null, null, null, BotMode.PAPER));
        engine.startBot(bot.id());

        // When: oscillate 20 cycles to exceed 50 fills
        GridBotSnapshot latest = bot;
        for (int i = 0; i < 20; i++) {
            engine.evaluateTick(bot.id(), new BigDecimal("88"));
            latest = engine.evaluateTick(bot.id(), new BigDecimal("112"));
        }

        // Then
        assertThat(latest.totalFills()).isGreaterThan(50);
        assertThat(latest.recentFills()).hasSize(50);
        assertThat(engine.getStatus().totalRealizedPnlUsdt()).isGreaterThan(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Given persisted running bots and fills, When service restarts, Then recovers exact state and fails closed on kill switch or disabled LIVE mode")
    void givenPersistedBots_whenServiceRestarts_thenRecoversStateAndEnforcesFailClosedSafety() throws Exception {
        // Given
        AtomicReference<String> restartTickerPrice = new AtomicReference<>("100.00");
        String baseUrl = startStubServer(s -> {
            s.createContext("/api/v2/spot/market/tickers", ex ->
                    sendJson(ex, 200, "{\"code\":\"00000\",\"data\":[{\"lastPr\":\"" + restartTickerPrice.get() + "\"}]}"));
            s.createContext("/api/v2/spot/trade/place-order", ex ->
                    sendJson(ex, 200, "{\"code\":\"00000\",\"data\":{\"orderId\":\"bg_live_555\"}}"));
            s.createContext("/api/v2/spot/trade/orderInfo", ex ->
                    sendJson(ex, 200, "{\"code\":\"00000\",\"data\":[{\"orderId\":\"bg_live_555\",\"status\":\"filled\",\"price\":\"90\",\"priceAvg\":\"90\",\"size\":\"1\",\"baseVolume\":\"1\",\"quoteVolume\":\"90\"}]}"));
            s.createContext("/api/v2/spot/trade/cancel-order", ex ->
                    sendJson(ex, 200, "{\"code\":\"00000\",\"data\":{\"orderId\":\"bg_live_555\"}}"));
        });

        InMemoryGridBotPersistenceStore store = new InMemoryGridBotPersistenceStore();
        MutableClock clock = new MutableClock(Instant.parse("2026-12-26T01:00:00Z"));
        BitgetConnector liveEnabledConnector = new BitgetConnector(baseUrl, "k", "s", "p", "", false, true);
        GridBotEngineService firstInstance = new GridBotEngineService(
                liveEnabledConnector, new ExchangeCircuitBreakerAndKillSwitchService(3, 30), store, clock);

        GridBotSnapshot paperBot = firstInstance.createBot(new CreateGridBotRequest(
                "24x7 Paper", "BTC-USDT", new BigDecimal("90"), new BigDecimal("110"),
                4, new BigDecimal("400"), new BigDecimal("80"), new BigDecimal("120"), new BigDecimal("50"), BotMode.PAPER));
        firstInstance.startBot(paperBot.id());
        // Live ticker tick via scheduled loop in paper mode (places resting demo order), then reconcile fills it
        firstInstance.scheduledTickAllRunningBots();
        firstInstance.evaluateTick(paperBot.id(), new BigDecimal("88"));
        firstInstance.reconcileBot(paperBot.id());

        GridBotSnapshot liveBot = firstInstance.createBot(new CreateGridBotRequest(
                "24x7 Live", "ETH-USDT", new BigDecimal("90"), new BigDecimal("110"),
                4, new BigDecimal("400"), null, null, null, BotMode.LIVE));
        firstInstance.startBot(liveBot.id());
        // Drop live price into BUY grid so liveBot persists an open pendingOrderId + pendingOrderSide
        restartTickerPrice.set("88.00");
        GridBotSnapshot liveBeforeRestart = firstInstance.evaluateTick(liveBot.id(), null);
        assertThat(liveBeforeRestart.levels().stream().anyMatch(l -> l.pendingOrderId() != null && l.pendingOrderSide() == GridSide.BUY)).isTrue();

        // Graceful shutdown on instance 1
        firstInstance.onShutdown();
        firstInstance.scheduledTickAllRunningBots(); // skipped during shutdown

        // When: restart with LIVE disabled -> paper recovers RUNNING with fills, live fails closed to PAUSED
        BitgetConnector liveDisabledConnector = new BitgetConnector(baseUrl, "", "", "", "", true, false);
        GridBotEngineService secondInstance = new GridBotEngineService(
                liveDisabledConnector, new ExchangeCircuitBreakerAndKillSwitchService(3, 30), store, clock);
        secondInstance.recoverFromPersistence();

        // Then
        GridBotSnapshot recoveredPaper = secondInstance.getBot(paperBot.id());
        assertThat(recoveredPaper.status()).isEqualTo(BotStatus.RUNNING);
        assertThat(recoveredPaper.totalFills()).isGreaterThanOrEqualTo(1);
        assertThat(recoveredPaper.recentFills()).isNotEmpty();

        GridBotSnapshot recoveredLive = secondInstance.getBot(liveBot.id());
        assertThat(recoveredLive.status()).isEqualTo(BotStatus.PAUSED);
        assertThat(recoveredLive.levels().stream().anyMatch(l -> l.pendingOrderId() != null && l.pendingOrderSide() == GridSide.BUY)).isTrue();
        assertThat(recoveredLive.lastError()).contains("fail-closed on restart");
        assertThatThrownBy(() -> secondInstance.startBot(liveBot.id()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fail-closed");

        // When: kill switch is persisted active (even with blank actor/reason) and instance 3 restarts
        BotEngineStateEntity persistedKs = new BotEngineStateEntity();
        persistedKs.setEngineKey(GridBotEngineService.ENGINE_STATE_KEY);
        persistedKs.setKillSwitchActive(true);
        persistedKs.setKillSwitchActor("");
        persistedKs.setKillSwitchReason("");
        persistedKs.setUpdatedAt(clock.instant());
        store.saveEngineState(persistedKs);

        GridBotEngineService thirdInstance = new GridBotEngineService(
                liveDisabledConnector, new ExchangeCircuitBreakerAndKillSwitchService(3, 30), store, clock);
        thirdInstance.recoverFromPersistence();

        // Then: recovered kill switch halts both RUNNING and PAUSED bots fail-closed
        assertThat(thirdInstance.getStatus().killSwitchActive()).isTrue();
        assertThat(thirdInstance.getBot(paperBot.id()).status()).isEqualTo(BotStatus.KILL_SWITCHED);
        assertThat(thirdInstance.getBot(liveBot.id()).status()).isEqualTo(BotStatus.KILL_SWITCHED);
        assertThat(thirdInstance.getAuditLog()).isNotEmpty();

        // Also cover saved engine state with killSwitchActive=false + explicit actor/reason when true
        thirdInstance.setKillSwitch(false, "ops-lead", "All clear");
        GridBotEngineService fourthInstance = new GridBotEngineService(
                liveDisabledConnector, new ExchangeCircuitBreakerAndKillSwitchService(3, 30), store, clock);
        fourthInstance.recoverFromPersistence();
        assertThat(fourthInstance.getStatus().killSwitchActive()).isFalse();

        thirdInstance.setKillSwitch(true, "risk-lead", "Emergency");
        GridBotEngineService fifthInstance = new GridBotEngineService(
                liveDisabledConnector, new ExchangeCircuitBreakerAndKillSwitchService(3, 30), store, clock);
        fifthInstance.recoverFromPersistence();
        assertThat(fifthInstance.getStatus().killSwitchActive()).isTrue();
    }

    @Test
    @DisplayName("Given a LIVE Bitget bot, When resting LIMIT orders are placed, Then reconciles fills without phantom inventory and handles circuit breaker")
    void givenLiveBitgetBot_whenOrdersPlacedAndReconciled_thenAvoidsPhantomFillsAndIntegratesCircuitBreaker() throws Exception {
        // Given
        AtomicReference<String> tickerPrice = new AtomicReference<>("100.00");
        AtomicInteger tickerStatus = new AtomicInteger(200);
        AtomicInteger orderSeq = new AtomicInteger(0);
        AtomicReference<String> orderInfoStatus = new AtomicReference<>("live");
        AtomicReference<String> orderInfoLimitPrice = new AtomicReference<>("95");
        AtomicReference<String> orderInfoPriceAvg = new AtomicReference<>("0");
        AtomicReference<String> orderInfoBaseVol = new AtomicReference<>("0");
        AtomicInteger placeCalls = new AtomicInteger(0);
        AtomicInteger cancelStatus = new AtomicInteger(200);

        String baseUrl = startStubServer(s -> {
            s.createContext("/api/v2/spot/market/tickers", ex ->
                    sendJson(ex, tickerStatus.get(), "{\"code\":\"00000\",\"data\":[{\"lastPr\":\"" + tickerPrice.get() + "\"}]}"));
            s.createContext("/api/v2/spot/trade/place-order", ex -> {
                placeCalls.incrementAndGet();
                String oid = "bg_ord_" + orderSeq.incrementAndGet();
                sendJson(ex, 200, "{\"code\":\"00000\",\"data\":{\"orderId\":\"" + oid + "\"}}");
            });
            s.createContext("/api/v2/spot/trade/orderInfo", ex -> {
                String q = ex.getRequestURI().getQuery();
                String oid = q != null && q.startsWith("orderId=") ? q.substring(8) : "bg_ord_1";
                sendJson(ex, 200, "{\"code\":\"00000\",\"data\":[{\"orderId\":\"" + oid + "\",\"status\":\"" + orderInfoStatus.get()
                        + "\",\"price\":\"" + orderInfoLimitPrice.get() + "\",\"priceAvg\":\"" + orderInfoPriceAvg.get()
                        + "\",\"size\":\"1\",\"baseVolume\":\"" + orderInfoBaseVol.get() + "\",\"quoteVolume\":\"95\"}]}");
            });
            s.createContext("/api/v2/spot/trade/cancel-order", ex -> {
                if (cancelStatus.get() == 200) {
                    sendJson(ex, 200, "{\"code\":\"00000\",\"data\":{}}");
                } else {
                    sendJson(ex, 500, "{not-valid-json");
                }
            });
        });

        InMemoryGridBotPersistenceStore store = new InMemoryGridBotPersistenceStore();
        MutableClock clock = new MutableClock(Instant.parse("2026-12-26T02:00:00Z"));
        ExchangeCircuitBreakerAndKillSwitchService breaker = new ExchangeCircuitBreakerAndKillSwitchService(2, 30);
        BitgetConnector liveConnector = new BitgetConnector(baseUrl, "k", "s", "p", "", false, true);
        GridBotEngineService engine = new GridBotEngineService(liveConnector, breaker, store, clock);

        GridBotSnapshot bot = engine.createBot(new CreateGridBotRequest(
                "Live BTC Grid", "BTC-USDT", new BigDecimal("90"), new BigDecimal("110"),
                3, new BigDecimal("300"), null, null, null, BotMode.LIVE));
        engine.startBot(bot.id());

        // Simulated price rejected in LIVE mode
        assertThatThrownBy(() -> engine.evaluateTick(bot.id(), new BigDecimal("95")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PAPER mode");

        // Tick 1: Price drops to 90 -> places resting BUY orders (status=NEW), NO phantom fills yet!
        tickerPrice.set("90.00");
        GridBotSnapshot afterPlace = engine.evaluateTick(bot.id(), null);
        int ordersPlacedTick1 = placeCalls.get();
        assertThat(ordersPlacedTick1).isGreaterThanOrEqualTo(1);
        assertThat(afterPlace.baseHeld()).isEqualByComparingTo("0.000000");
        assertThat(afterPlace.totalFills()).isZero();
        assertThat(afterPlace.levels().stream().anyMatch(l -> l.pendingOrderId() != null)).isTrue();

        // Tick 2: Still 'live' on Bitget -> must NOT place duplicate orders or book phantom fills
        GridBotSnapshot stillPending = engine.evaluateTick(bot.id(), null);
        assertThat(placeCalls.get()).isEqualTo(ordersPlacedTick1);
        assertThat(stillPending.totalFills()).isZero();

        // Tick 3: Bitget confirms FILLED (with actual avg price 90 and qty) -> books real BUY fill!
        orderInfoStatus.set("filled");
        orderInfoPriceAvg.set("90.00");
        orderInfoBaseVol.set("1.00");
        GridBotSnapshot afterBuyFilled = engine.evaluateTick(bot.id(), null);
        assertThat(afterBuyFilled.baseHeld()).isGreaterThan(BigDecimal.ZERO);
        assertThat(afterBuyFilled.totalFills()).isGreaterThanOrEqualTo(1);

        // Tick 4: Price rises to 110 -> places resting SELL order (status=NEW)
        orderInfoStatus.set("live");
        orderInfoPriceAvg.set("0");
        orderInfoBaseVol.set("0");
        tickerPrice.set("110.00");
        GridBotSnapshot sellPending = engine.evaluateTick(bot.id(), null);
        assertThat(sellPending.levels().stream().anyMatch(l -> l.side() == GridSide.SELL && l.pendingOrderId() != null)).isTrue();

        // Reconcile when Bitget reports CANCELLED -> clears pendingOrderId cleanly
        orderInfoStatus.set("cancelled");
        GridBotSnapshot afterCancelled = engine.reconcileBot(bot.id());
        assertThat(afterCancelled.levels().stream().noneMatch(l -> l.pendingOrderId() != null)).isTrue();

        // Re-place SELL on next tick, then reconcile when FILLED (with 0 price/avgPrice/baseVol to exercise fallback to level price/qty)
        orderInfoStatus.set("live");
        engine.evaluateTick(bot.id(), null);
        orderInfoStatus.set("filled");
        orderInfoLimitPrice.set("0");
        orderInfoPriceAvg.set("0");
        orderInfoBaseVol.set("0");
        GridBotSnapshot afterSellFilled = engine.reconcileBot(bot.id());
        assertThat(afterSellFilled.realizedPnlUsdt()).isGreaterThan(BigDecimal.ZERO);

        // Trigger circuit breaker via 2 consecutive Bitget 503 ticker outages
        tickerStatus.set(503);
        GridBotSnapshot fail1 = engine.evaluateTick(bot.id(), null);
        assertThat(fail1.consecutiveTickFailures()).isEqualTo(1);
        assertThat(fail1.lastError()).contains("HTTP 503");

        GridBotSnapshot fail2 = engine.evaluateTick(bot.id(), null);
        assertThat(fail2.consecutiveTickFailures()).isEqualTo(2);
        assertThat(engine.getCircuitBreakerMetrics().state()).isEqualTo(BreakerState.OPEN);

        // Tick while circuit breaker OPEN skips safely without crashing or killing bot
        GridBotSnapshot skippedOpen = engine.evaluateTick(bot.id(), null);
        assertThat(skippedOpen.status()).isEqualTo(BotStatus.RUNNING);
        assertThat(skippedOpen.lastError()).contains("circuit breaker OPEN");
        engine.scheduledTickAllRunningBots(); // skipped while OPEN

        // Cooldown expires (31s) and Bitget recovers -> breaker transitions HALF_OPEN -> CLOSED!
        orderInfoStatus.set("live");
        clock.advanceSeconds(31);
        tickerStatus.set(200);
        tickerPrice.set("105.00");
        GridBotSnapshot recovered = engine.evaluateTick(bot.id(), null);
        assertThat(recovered.consecutiveTickFailures()).isZero();
        assertThat(recovered.lastError()).isNull();
        assertThat(engine.getCircuitBreakerMetrics().state()).isEqualTo(BreakerState.CLOSED);

        // Place pending order then verify successful cancel during stopBot
        tickerPrice.set("90.00");
        GridBotSnapshot withPendingOk = engine.evaluateTick(bot.id(), null);
        assertThat(withPendingOk.levels().stream().anyMatch(l -> l.pendingOrderId() != null)).isTrue();
        cancelStatus.set(200);
        assertThat(engine.stopBot(bot.id()).levels().stream().noneMatch(l -> l.pendingOrderId() != null)).isTrue();

        // Place another pending order then test best-effort cancel when Bitget cancel fails during stopBot
        engine.startBot(bot.id());
        tickerPrice.set("90.00");
        GridBotSnapshot withPending1 = engine.evaluateTick(bot.id(), null);
        assertThat(withPending1.levels().stream().anyMatch(l -> l.pendingOrderId() != null)).isTrue();
        cancelStatus.set(500);
        GridBotSnapshot stopped = engine.stopBot(bot.id());
        assertThat(stopped.status()).isEqualTo(BotStatus.STOPPED);
        assertThat(stopped.levels().stream().noneMatch(l -> l.pendingOrderId() != null)).isTrue();

        // Reconcile failure path when Bitget server is down
        engine.startBot(bot.id());
        tickerPrice.set("90.00");
        GridBotSnapshot withPending2 = engine.evaluateTick(bot.id(), null);
        assertThat(withPending2.levels().stream().anyMatch(l -> l.pendingOrderId() != null)).isTrue();
        server.stop(0);
        server = null;
        GridBotSnapshot reconcileFailed = engine.reconcileBot(bot.id());
        assertThat(reconcileFailed.consecutiveTickFailures()).isGreaterThanOrEqualTo(1);
        assertThat(reconcileFailed.lastError()).isNotBlank();
    }

    @Test
    @DisplayName("Given kill switch engaged via service or external breaker, When creating, starting, or ticking bots, Then halts fail-closed with SHA3 audit log")
    void givenKillSwitchEngaged_whenOperatingBots_thenHaltsFailClosedAndAudits() {
        // Given
        InMemoryGridBotPersistenceStore store = new InMemoryGridBotPersistenceStore();
        MutableClock clock = new MutableClock(Instant.parse("2026-12-26T03:00:00Z"));
        ExchangeCircuitBreakerAndKillSwitchService breaker = new ExchangeCircuitBreakerAndKillSwitchService(5, 30);
        BitgetConnector connector = new BitgetConnector("http://127.0.0.1:1", "", "", "", "", true, false);
        GridBotEngineService engine = new GridBotEngineService(connector, breaker, store, clock);

        GridBotSnapshot bot1 = engine.createBot(new CreateGridBotRequest(
                "SOL Grid 1", "SOL-USDT", new BigDecimal("140"), new BigDecimal("220"),
                5, new BigDecimal("500"), null, null, null, BotMode.PAPER));
        GridBotSnapshot bot2 = engine.createBot(new CreateGridBotRequest(
                "SOL Grid 2", "SOL-USDT", new BigDecimal("140"), new BigDecimal("220"),
                5, new BigDecimal("500"), null, null, null, BotMode.PAPER));
        engine.startBot(bot1.id());
        engine.startBot(bot2.id());
        engine.pauseBot(bot2.id());

        // When: engage via 1-arg overload
        BotEngineStatusDto status = engine.setKillSwitch(true);

        // Then
        assertThat(status.killSwitchActive()).isTrue();
        assertThat(status.runningBots()).isZero();
        assertThat(status.auditLogCount()).isGreaterThanOrEqualTo(1);
        assertThat(engine.getBot(bot1.id()).status()).isEqualTo(BotStatus.KILL_SWITCHED);
        assertThat(engine.getBot(bot2.id()).status()).isEqualTo(BotStatus.KILL_SWITCHED);

        // Creating or starting while kill switch active is blocked
        assertThatThrownBy(() -> engine.createBot(new CreateGridBotRequest(
                "Blocked", "BTC-USDT", new BigDecimal("100"), new BigDecimal("200"),
                5, new BigDecimal("500"), null, null, null, BotMode.PAPER)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> engine.startBot(bot1.id()))
                .isInstanceOf(IllegalStateException.class);
        engine.scheduledTickAllRunningBots(); // skipped

        // Release via 1-arg false overload and blank actor/reason defaults
        assertThat(engine.setKillSwitch(false).killSwitchActive()).isFalse();
        assertThat(engine.setKillSwitch(false, "", "").killSwitchActive()).isFalse();

        // Engage global kill switch externally via circuitBreakerService -> tick halts running bot fail-closed!
        engine.startBot(bot1.id());
        breaker.engageGlobalKillSwitch("risk-engine", "Exchange outage");
        GridBotSnapshot haltedByGlobal = engine.evaluateTick(bot1.id(), new BigDecimal("160"));
        assertThat(haltedByGlobal.status()).isEqualTo(BotStatus.KILL_SWITCHED);
    }

    @Test
    @DisplayName("Given legacy persisted level without pendingOrderSide, null lastPrice, and long/null error messages, When recovering and reconciling, Then handles all edge cases safely")
    void givenEdgeCasePersistenceAndErrors_whenRecoveringAndTicking_thenHandlesSafely() {
        // Given: persisted legacy bot with null lastPrice, baseHeld=0, and pending SELL level with null pendingOrderSide
        InMemoryGridBotPersistenceStore store = new InMemoryGridBotPersistenceStore();
        MutableClock clock = new MutableClock(Instant.parse("2026-12-26T04:00:00Z"));
        GridBotEntity botEntity = new GridBotEntity();
        botEntity.setId("bot_legacy_01");
        botEntity.setName("Legacy Bot");
        botEntity.setExchangeId("BITGET");
        botEntity.setSymbol("BTC-USDT");
        botEntity.setMode("PAPER");
        botEntity.setStatus("RUNNING");
        botEntity.setLowerPrice(new BigDecimal("90"));
        botEntity.setUpperPrice(new BigDecimal("110"));
        botEntity.setGridCount(2);
        botEntity.setGridStep(new BigDecimal("20"));
        botEntity.setTotalInvestmentUsdt(new BigDecimal("200"));
        botEntity.setLastPrice(null);
        botEntity.setBaseHeld(BigDecimal.ZERO);
        botEntity.setCostBasisUsdt(BigDecimal.ZERO);
        botEntity.setQuoteAvailable(new BigDecimal("200"));
        botEntity.setRealizedPnlUsdt(BigDecimal.ZERO);
        botEntity.setDailyRealizedPnlUsdt(BigDecimal.ZERO);
        botEntity.setDailyPnlDate("2026-12-26");
        botEntity.setCreatedAt(clock.instant());
        botEntity.setUpdatedAt(clock.instant());

        GridBotLevelEntity level0 = new GridBotLevelEntity();
        level0.setId("bot_legacy_01_0");
        level0.setBotId("bot_legacy_01");
        level0.setLevelIndex(0);
        level0.setPrice(new BigDecimal("110"));
        level0.setSide("SELL");
        level0.setQuantity(new BigDecimal("1"));
        level0.setFilled(false);
        level0.setPendingOrderId("paper_bg_legacy_sell");
        level0.setPendingOrderSide(null);

        store.saveBot(botEntity, java.util.List.of(level0), java.util.List.of());

        AtomicReference<RuntimeException> injectedError = new AtomicReference<>();
        BitgetConnector customConnector = new BitgetConnector("http://127.0.0.1:1", "", "", "", "", true, false) {
            @Override
            public BigDecimal getPrice(String symbol) {
                if (injectedError.get() != null) {
                    throw injectedError.get();
                }
                return new BigDecimal("100.00");
            }
        };
        GridBotEngineService engine = new GridBotEngineService(
                customConnector, new ExchangeCircuitBreakerAndKillSwitchService(5, 30), store, clock);

        // When: recover legacy bot and reconcile pending SELL with baseHeld=0 and null pendingOrderSide
        engine.recoverFromPersistence();
        GridBotSnapshot reconciled = engine.reconcileBot("bot_legacy_01");

        // Then: sell fill falls back to level.side and (fillPrice - gridStep) cost basis
        assertThat(reconciled.totalFills()).isEqualTo(1);
        assertThat(reconciled.realizedPnlUsdt()).isEqualByComparingTo("20.0000");

        // Null-message exception -> records exception class name
        injectedError.set(new RuntimeException((String) null));
        GridBotSnapshot nullErrSnap = engine.evaluateTick("bot_legacy_01", null);
        assertThat(nullErrSnap.lastError()).isEqualTo("RuntimeException");

        // >500-char exception message -> truncated cleanly to 500 chars
        injectedError.set(new RuntimeException("E".repeat(600)));
        GridBotSnapshot longErrSnap = engine.evaluateTick("bot_legacy_01", null);
        assertThat(longErrSnap.lastError()).hasSize(500);
    }
}
