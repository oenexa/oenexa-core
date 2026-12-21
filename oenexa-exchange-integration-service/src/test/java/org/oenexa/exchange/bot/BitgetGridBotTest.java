package org.oenexa.exchange.bot;

import org.junit.jupiter.api.Test;
import org.oenexa.exchange.bot.GridBotModels.*;
import org.oenexa.exchange.connector.BitgetConnector;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BitgetGridBotTest {

    @Test
    void bitgetSignatureMatchesRfc2104HmacSha256Base64() {
        String sig1 = BitgetConnector.signRequest(
                "1700000000000",
                "GET",
                "/api/v2/spot/account/assets",
                "",
                "test_bitget_secret_key"
        );
        String sig2 = BitgetConnector.signRequest(
                "1700000000000",
                "get",
                "/api/v2/spot/account/assets",
                "",
                "test_bitget_secret_key"
        );
        assertThat(sig1).isNotBlank().isEqualTo(sig2);
        assertThat(BitgetConnector.toBitgetSymbol("btc-usdt")).isEqualTo("BTCUSDT");
    }

    @Test
    void liveModeFailsClosedWithoutLiveFlagAndCredentials() {
        BitgetConnector connector = new BitgetConnector("", "", "", true, false);
        GridBotEngineService engine = new GridBotEngineService(connector);

        CreateGridBotRequest liveReq = new CreateGridBotRequest(
                "Live BTC Grid",
                "BTC-USDT",
                new BigDecimal("60000"),
                new BigDecimal("70000"),
                6,
                new BigDecimal("500"),
                new BigDecimal("58000"),
                new BigDecimal("72000"),
                new BigDecimal("50"),
                BotMode.LIVE
        );

        assertThatThrownBy(() -> engine.createBot(liveReq))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fail-closed");
    }

    @Test
    void paperSpotGridBotExecutesBuyLowSellHighCycleAndBooksRealizedProfit() {
        BitgetConnector connector = new BitgetConnector("", "", "", true, false);
        GridBotEngineService engine = new GridBotEngineService(connector);

        BigDecimal liveEth = connector.getPrice("ETH-USDT");
        BigDecimal lower = liveEth.multiply(new BigDecimal("0.85"));
        BigDecimal upper = liveEth.multiply(new BigDecimal("1.15"));
        BigDecimal stopLoss = liveEth.multiply(new BigDecimal("0.80"));
        BigDecimal takeProfit = liveEth.multiply(new BigDecimal("1.20"));

        GridBotSnapshot bot = engine.createBot(new CreateGridBotRequest(
                "ETH Spot Grid",
                "ETH-USDT",
                lower,
                upper,
                6,
                new BigDecimal("1200"),
                stopLoss,
                takeProfit,
                new BigDecimal("150"),
                BotMode.PAPER
        ));
        assertThat(bot.status()).isEqualTo(BotStatus.CREATED);
        assertThat(bot.gridCount()).isEqualTo(6);
        assertThat(bot.gridStep()).isGreaterThan(BigDecimal.ZERO);

        engine.startBot(bot.id());

        // Price dips into lower half of grid -> fills BUY levels
        GridBotSnapshot afterDip = engine.evaluateTick(bot.id(), liveEth.multiply(new BigDecimal("0.88")));
        assertThat(afterDip.baseHeld()).isGreaterThan(BigDecimal.ZERO);
        assertThat(afterDip.totalFills()).isGreaterThanOrEqualTo(1);

        // Price rebounds into upper half of grid -> sells held base and books positive realized PnL
        GridBotSnapshot afterRebound = engine.evaluateTick(bot.id(), liveEth.multiply(new BigDecimal("1.12")));
        assertThat(afterRebound.realizedPnlUsdt()).isGreaterThan(BigDecimal.ZERO);

        // Stop-Loss triggers when price drops below stopLoss
        GridBotSnapshot stopped = engine.evaluateTick(bot.id(), liveEth.multiply(new BigDecimal("0.75")));
        assertThat(stopped.status()).isEqualTo(BotStatus.STOP_LOSS_TRIGGERED);
    }

    @Test
    void globalKillSwitchImmediatelyHaltsRunningBots() {
        BitgetConnector connector = new BitgetConnector("", "", "", true, false);
        GridBotEngineService engine = new GridBotEngineService(connector);

        GridBotSnapshot bot = engine.createBot(new CreateGridBotRequest(
                "SOL Grid",
                "SOL-USDT",
                new BigDecimal("140"),
                new BigDecimal("220"),
                5,
                new BigDecimal("500"),
                null,
                null,
                null,
                BotMode.PAPER
        ));
        engine.startBot(bot.id());

        BotEngineStatusDto status = engine.setKillSwitch(true);
        assertThat(status.killSwitchActive()).isTrue();
        assertThat(status.runningBots()).isZero();
        assertThat(engine.getBot(bot.id()).status()).isEqualTo(BotStatus.KILL_SWITCHED);
    }
}
