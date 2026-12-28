package org.oenexa.exchange.connector.venue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.util.AesEncryptionUtils;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.common.model.OrderSide;
import org.oenexa.exchange.common.model.OrderType;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.trading.dto.ExchangeBalanceDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.trading.entity.ExchangeOrderStatus;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("BitgetConnector: Strict Live Pricing, Order Reconciliation, Vault Decryption & Signed Spot v2 API")
class BitgetConnectorTest {

    private static final String TEST_ENC_KEY = "test-master-encryption-key-32-bytes!";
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

    @Test
    @DisplayName("Given BitgetConnector constructors and symbol helper, When queried, Then defaults and normalization behave deterministically")
    void givenConstructorsAndSymbols_whenQueried_thenBehaveDeterministically() {
        // Given
        BitgetConnector defaultConnector = new BitgetConnector();
        BitgetConnector fiveArgConnector = new BitgetConnector("", "", "", true, false);
        BitgetConnector blankBaseConnector = new BitgetConnector(" ", null, null, null, null, true, true);
        BitgetConnector partialKeyConnector = new BitgetConnector("http://127.0.0.1:1", "k", "", "p", "", true, true);
        BitgetConnector partialPassConnector = new BitgetConnector("http://127.0.0.1:1", "k", "s", "", "", true, true);
        BitgetConnector liveConnector = new BitgetConnector("http://127.0.0.1:1", "k", "s", "p", TEST_ENC_KEY, false, true);

        // When / Then
        assertThat(defaultConnector.getExchangeId()).isEqualTo(ExchangeId.BITGET);
        assertThat(fiveArgConnector.isDemoModeDefault()).isTrue();
        assertThat(BitgetConnector.parseDemoModeFlag("false")).isFalse();
        assertThat(BitgetConnector.parseDemoModeFlag("true")).isTrue();
        assertThat(blankBaseConnector.isApiKeyConfigured()).isFalse();
        assertThat(blankBaseConnector.isDemoModeDefault()).isTrue();
        assertThat(blankBaseConnector.isLiveTradingEnabled()).isFalse();
        assertThat(partialKeyConnector.isApiKeyConfigured()).isFalse();
        assertThat(partialPassConnector.isApiKeyConfigured()).isFalse();
        assertThat(liveConnector.isApiKeyConfigured()).isTrue();
        assertThat(liveConnector.isDemoModeDefault()).isFalse();
        assertThat(liveConnector.isLiveTradingEnabled()).isTrue();

        assertThat(BitgetConnector.toBitgetSymbol(null)).isEqualTo("BTCUSDT");
        assertThat(BitgetConnector.toBitgetSymbol("   ")).isEqualTo("BTCUSDT");
        assertThat(BitgetConnector.toBitgetSymbol("eth_usdt")).isEqualTo("ETHUSDT");
        assertThat(BitgetConnector.toBitgetSymbol("sol/usdt")).isEqualTo("SOLUSDT");

        String sigNullBody = BitgetConnector.signRequest("1700000000000", "GET", "/test", null, "secret");
        assertThat(sigNullBody).isNotBlank();
        assertThatThrownBy(() -> BitgetConnector.signRequest("1", "GET", "/test", "", "secret", "NO_SUCH_ALGO"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("HMAC-SHA256");
    }

    @Test
    @DisplayName("Given Bitget live ticker endpoint, When responding with valid or invalid payloads, Then strict live price succeeds or fails closed")
    void givenBitgetTickerEndpoint_whenQueriedStrictly_thenSucceedsOrFailsClosed() throws Exception {
        // Given
        AtomicReference<String> bodyRef = new AtomicReference<>("{\"code\":\"00000\",\"data\":[{\"lastPr\":\"64250.55\"}]}");
        AtomicInteger statusRef = new AtomicInteger(200);
        String baseUrl = startStubServer(s -> s.createContext("/api/v2/spot/market/tickers", ex ->
                sendJson(ex, statusRef.get(), bodyRef.get())));

        BitgetConnector connector = new BitgetConnector(baseUrl, "", "", "", "", true, false);

        // When / Then: valid live price
        assertThat(connector.getLivePriceStrict("BTC-USDT")).isEqualByComparingTo("64250.5500");
        assertThat(connector.getPrice("BTC-USDT")).isEqualByComparingTo("64250.5500");

        // Non-200 HTTP
        statusRef.set(503);
        assertThatThrownBy(() -> connector.getLivePriceStrict("BTC-USDT"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("HTTP 503");

        // Empty data array
        statusRef.set(200);
        bodyRef.set("{\"code\":\"00000\",\"data\":[]}");
        assertThatThrownBy(() -> connector.getLivePriceStrict("BTC-USDT"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty data");

        // Non-array data
        bodyRef.set("{\"code\":\"00000\",\"data\":{}}");
        assertThatThrownBy(() -> connector.getLivePriceStrict("BTC-USDT"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty data");

        // Blank lastPr
        bodyRef.set("{\"code\":\"00000\",\"data\":[{\"lastPr\":\"\"}]}");
        assertThatThrownBy(() -> connector.getLivePriceStrict("BTC-USDT"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing lastPr");

        // Zero price
        bodyRef.set("{\"code\":\"00000\",\"data\":[{\"lastPr\":\"0\"}]}");
        assertThatThrownBy(() -> connector.getLivePriceStrict("BTC-USDT"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("non-positive");

        // Malformed JSON -> unreachable/parse failure
        bodyRef.set("{not-json");
        assertThatThrownBy(() -> connector.getLivePriceStrict("BTC-USDT"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unreachable");

        // Non-strict getPrice falls back to AbstractExchangeConnector when Bitget fails
        assertThat(connector.getPrice("BTC-USDT")).isGreaterThan(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Given Bitget placeOrder in paper and live modes, When placing orders, Then enforces fail-closed gates, signs requests, and handles errors")
    void givenBitgetPlaceOrder_whenInvokedAcrossModes_thenHandlesAllPaths() throws Exception {
        // Given
        AtomicReference<String> lastPapHeader = new AtomicReference<>();
        AtomicReference<String> lastApiKey = new AtomicReference<>();
        AtomicReference<String> responseJson = new AtomicReference<>("{\"code\":\"00000\",\"data\":{\"orderId\":\"bg_10001\"}}");

        String baseUrl = startStubServer(s -> {
            s.createContext("/api/v2/spot/trade/place-order", ex -> {
                lastPapHeader.set(ex.getRequestHeaders().getFirst("paptrading"));
                lastApiKey.set(ex.getRequestHeaders().getFirst("ACCESS-KEY"));
                sendJson(ex, 200, responseJson.get());
            });
            s.createContext("/api/v2/spot/market/tickers", ex ->
                    sendJson(ex, 200, "{\"code\":\"00000\",\"data\":[{\"lastPr\":\"3100.00\"}]}"));
        });

        // 1) Fail-closed when live mode disabled
        BitgetConnector failClosed = new BitgetConnector(baseUrl, "k", "s", "p", "", false, false);
        ExchangeOrderRequestDto limitReq = new ExchangeOrderRequestDto(
                "cid-1", "ETH-USDT", OrderSide.BUY, OrderType.LIMIT, new BigDecimal("3000"), new BigDecimal("0.5"));
        assertThatThrownBy(() -> failClosed.placeOrder(limitReq, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fail-closed");

        // 2) Fail-closed when live enabled but missing credentials
        BitgetConnector missingCredsLive = new BitgetConnector(baseUrl, "", "", "", "", false, true);
        assertThatThrownBy(() -> missingCredsLive.placeOrder(limitReq, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("required for live Bitget orders");

        // 3) Paper simulated fill without credentials (with blank clientOrderId and null price)
        BitgetConnector paperNoCreds = new BitgetConnector(baseUrl, "", "", "", "", true, false);
        ExchangeOrderRequestDto marketReq = new ExchangeOrderRequestDto(
                " ", "ETH-USDT", OrderSide.BUY, OrderType.MARKET, null, new BigDecimal("0.5"));
        ExchangeOrderResponseDto simResp = paperNoCreds.placeOrder(marketReq, null);
        assertThat(simResp.status()).isEqualTo(ExchangeOrderStatus.FILLED);
        assertThat(simResp.exchangeOrderId()).startsWith("paper_bg_");
        assertThat(simResp.clientOrderId()).startsWith("paper_");

        ExchangeOrderRequestDto zeroPriceReq = new ExchangeOrderRequestDto(
                null, "ETH-USDT", OrderSide.SELL, OrderType.LIMIT, BigDecimal.ZERO, new BigDecimal("0.5"));
        assertThat(paperNoCreds.placeOrder(zeroPriceReq, null).status()).isEqualTo(ExchangeOrderStatus.FILLED);

        // 4) Paper signed HTTP order with AES-encrypted vault credentials (v1:...)
        BitgetConnector demoWithVault = new BitgetConnector(baseUrl, "", "", "", TEST_ENC_KEY, true, false);
        ExchangeCredentialsEntity vaultCreds = new ExchangeCredentialsEntity();
        vaultCreds.setExchangeId(ExchangeId.BITGET);
        vaultCreds.setIsTestnet(true);
        vaultCreds.setApiKeyEncrypted(AesEncryptionUtils.encrypt("vault-bg-key", TEST_ENC_KEY));
        vaultCreds.setApiSecretEncrypted(AesEncryptionUtils.encrypt("vault-bg-secret", TEST_ENC_KEY));
        vaultCreds.setPassphraseEncrypted(AesEncryptionUtils.encrypt("vault-bg-pass", TEST_ENC_KEY));

        ExchangeOrderResponseDto demoResp = demoWithVault.placeOrder(marketReq, vaultCreds);
        assertThat(demoResp.status()).isEqualTo(ExchangeOrderStatus.NEW);
        assertThat(demoResp.exchangeOrderId()).isEqualTo("bg_10001");
        assertThat(demoResp.message()).contains("Demo");
        assertThat(lastPapHeader.get()).isEqualTo("1");
        assertThat(lastApiKey.get()).isEqualTo("vault-bg-key");

        // 5) Vault decryption fails closed when encryptionKey is blank
        BitgetConnector missingEncKey = new BitgetConnector(baseUrl, "", "", "", "", true, false);
        assertThatThrownBy(() -> missingEncKey.placeOrder(limitReq, vaultCreds))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("EXCHANGE_ENCRYPTION_KEY");

        // 6) Live signed order accepted (no paptrading header, plaintext credentials)
        BitgetConnector liveConnector = new BitgetConnector(baseUrl, "live-k", "live-s", "live-p", TEST_ENC_KEY, false, true);
        ExchangeCredentialsEntity liveCreds = new ExchangeCredentialsEntity();
        liveCreds.setIsTestnet(false);
        liveCreds.setApiKeyEncrypted("plain-live-key");
        liveCreds.setApiSecretEncrypted("plain-live-secret");
        liveCreds.setPassphraseEncrypted("plain-live-pass");

        ExchangeOrderResponseDto liveResp = liveConnector.placeOrder(limitReq, liveCreds);
        assertThat(liveResp.status()).isEqualTo(ExchangeOrderStatus.NEW);
        assertThat(liveResp.message()).contains("Spot order accepted");
        assertThat(lastPapHeader.get()).isNull();
        assertThat(lastApiKey.get()).isEqualTo("plain-live-key");

        // 7) Bitget error code rejected
        responseJson.set("{\"code\":\"40001\",\"msg\":\"Insufficient balance\"}");
        assertThatThrownBy(() -> liveConnector.placeOrder(limitReq, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("40001");

        // 8) Unreachable endpoint: paper falls back to simulated fill; live throws
        server.stop(0);
        server = null;
        assertThat(demoWithVault.placeOrder(limitReq, vaultCreds).status()).isEqualTo(ExchangeOrderStatus.FILLED);
        assertThatThrownBy(() -> liveConnector.placeOrder(limitReq, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("submission failed");
    }

    @Test
    @DisplayName("Given Bitget orderInfo endpoint, When polling order status, Then maps all Bitget states and handles errors")
    void givenOrderInfoEndpoint_whenPollingStatus_thenMapsStatesAndHandlesErrors() throws Exception {
        // Given
        AtomicReference<String> orderJson = new AtomicReference<>();
        String baseUrl = startStubServer(s -> {
            s.createContext("/api/v2/spot/trade/orderInfo", ex -> sendJson(ex, 200, orderJson.get()));
            s.createContext("/api/v2/spot/market/tickers", ex ->
                    sendJson(ex, 200, "{\"code\":\"00000\",\"data\":[{\"lastPr\":\"100.00\"}]}"));
        });

        BitgetConnector paper = new BitgetConnector(baseUrl, "", "", "", "", true, false);
        BitgetConnector liveNoCreds = new BitgetConnector(baseUrl, "", "", "", "", false, true);
        BitgetConnector live = new BitgetConnector(baseUrl, "k", "s", "p", "", false, true);

        // Blank / null orderId
        assertThatThrownBy(() -> live.getOrderStatus(null, "BTC-USDT", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> live.getOrderStatus("  ", "BTC-USDT", null))
                .isInstanceOf(IllegalArgumentException.class);

        // Paper simulated status
        assertThat(paper.getOrderStatus("paper_bg_123", "BTC-USDT", null).status())
                .isEqualTo(ExchangeOrderStatus.FILLED);
        assertThat(paper.getOrderStatus("bg_no_creds", "BTC-USDT", null).status())
                .isEqualTo(ExchangeOrderStatus.FILLED);

        // Live without credentials fails closed
        assertThatThrownBy(() -> liveNoCreds.getOrderStatus("bg_1", "BTC-USDT", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("credentials are required");

        // FILLED (sell, market, priceAvg > 0)
        orderJson.set("{\"code\":\"00000\",\"data\":[{\"orderId\":\"bg_1\",\"clientOid\":\"c1\",\"side\":\"sell\",\"orderType\":\"market\",\"status\":\"filled\",\"price\":\"99\",\"priceAvg\":\"101.5\",\"size\":\"2\",\"baseVolume\":\"2\",\"quoteVolume\":\"203\"}]}");
        ExchangeOrderResponseDto filled = live.getOrderStatus("bg_1", "BTC-USDT", null);
        assertThat(filled.status()).isEqualTo(ExchangeOrderStatus.FILLED);
        assertThat(filled.side()).isEqualTo(OrderSide.SELL);
        assertThat(filled.orderType()).isEqualTo(OrderType.MARKET);
        assertThat(filled.executedVwap()).isEqualByComparingTo("101.5");
        assertThat(filled.executedQuantity()).isEqualByComparingTo("2");

        // PARTIALLY_FILLED (priceAvg blank -> fallback to limit price)
        orderJson.set("{\"code\":\"00000\",\"data\":[{\"orderId\":\"bg_2\",\"side\":\"buy\",\"orderType\":\"limit\",\"status\":\"partially_filled\",\"price\":\"98.5\",\"priceAvg\":\"\",\"size\":\"2\",\"baseVolume\":\"1\",\"quoteVolume\":\"98.5\"}]}");
        ExchangeOrderResponseDto partial = live.getOrderStatus("bg_2", "BTC-USDT", null);
        assertThat(partial.status()).isEqualTo(ExchangeOrderStatus.PARTIALLY_FILLED);
        assertThat(partial.executedVwap()).isEqualByComparingTo("98.5");

        // CANCELLED / CANCELED / REJECTED / NEW
        orderJson.set("{\"code\":\"00000\",\"data\":[{\"orderId\":\"bg_3\",\"status\":\"cancelled\",\"price\":\"0\",\"priceAvg\":\"0\"}]}");
        assertThat(live.getOrderStatus("bg_3", "BTC-USDT", null).status()).isEqualTo(ExchangeOrderStatus.CANCELLED);

        orderJson.set("{\"code\":\"00000\",\"data\":[{\"orderId\":\"bg_3b\",\"status\":\"canceled\"}]}");
        assertThat(live.getOrderStatus("bg_3b", "BTC-USDT", null).status()).isEqualTo(ExchangeOrderStatus.CANCELLED);

        orderJson.set("{\"code\":\"00000\",\"data\":[{\"orderId\":\"bg_4\",\"status\":\"rejected\"}]}");
        assertThat(live.getOrderStatus("bg_4", "BTC-USDT", null).status()).isEqualTo(ExchangeOrderStatus.REJECTED);

        orderJson.set("{\"code\":\"00000\",\"data\":[{\"orderId\":\"bg_5\",\"status\":\"live\"}]}");
        assertThat(live.getOrderStatus("bg_5", "BTC-USDT", null).status()).isEqualTo(ExchangeOrderStatus.NEW);

        // Rejected code
        orderJson.set("{\"code\":\"40009\",\"msg\":\"Order not found\"}");
        assertThatThrownBy(() -> live.getOrderStatus("bg_x", "BTC-USDT", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("40009");

        // Empty data
        orderJson.set("{\"code\":\"00000\",\"data\":[]}");
        assertThatThrownBy(() -> live.getOrderStatus("bg_x", "BTC-USDT", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty data");

        // Non-array data
        orderJson.set("{\"code\":\"00000\",\"data\":null}");
        assertThatThrownBy(() -> live.getOrderStatus("bg_x", "BTC-USDT", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty data");

        // Unreachable
        server.stop(0);
        server = null;
        assertThatThrownBy(() -> live.getOrderStatus("bg_x", "BTC-USDT", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("lookup failed");
    }

    @Test
    @DisplayName("Given Bitget cancelOrder and getBalances endpoints, When invoked in paper and live modes, Then delegates or throws cleanly")
    void givenCancelAndBalances_whenInvoked_thenHandlesPaperLiveAndFallbackPaths() throws Exception {
        // Given
        AtomicReference<String> assetsJson = new AtomicReference<>(
                "{\"code\":\"00000\",\"data\":[{\"coin\":\"USDT\",\"available\":\"1500.5\",\"frozen\":\"100\"},{\"coin\":\"DOGE\",\"available\":\"0\",\"frozen\":\"0\"}]}"
        );
        AtomicInteger cancelCalls = new AtomicInteger();
        String baseUrl = startStubServer(s -> {
            s.createContext("/api/v2/spot/trade/cancel-order", ex -> {
                cancelCalls.incrementAndGet();
                sendJson(ex, 200, "{\"code\":\"00000\",\"data\":{\"orderId\":\"bg_9\"}}");
            });
            s.createContext("/api/v2/spot/account/assets", ex -> sendJson(ex, 200, assetsJson.get()));
        });

        BitgetConnector paperNoCreds = new BitgetConnector(baseUrl, "", "", "", "", true, false);
        BitgetConnector paperWithCreds = new BitgetConnector(baseUrl, "k", "s", "p", "", true, false);
        BitgetConnector liveWithCreds = new BitgetConnector(baseUrl, "k", "s", "p", "", false, true);

        // Cancel paths
        assertThat(paperNoCreds.cancelOrder("paper_bg_1", "BTC-USDT", null).status()).isEqualTo(ExchangeOrderStatus.CANCELLED);
        assertThat(paperWithCreds.cancelOrder("paper_bg_2", "BTC-USDT", null).status()).isEqualTo(ExchangeOrderStatus.CANCELLED);
        assertThat(cancelCalls.get()).isZero();

        assertThat(paperWithCreds.cancelOrder("bg_9", "BTC-USDT", null).status()).isEqualTo(ExchangeOrderStatus.CANCELLED);
        assertThat(liveWithCreds.cancelOrder("ord_live_1", "BTC-USDT", null).status()).isEqualTo(ExchangeOrderStatus.CANCELLED);
        assertThat(cancelCalls.get()).isEqualTo(2);

        // Balances paths (including explicit non-null credentials entity)
        assertThat(paperNoCreds.getBalances(null)).isNotEmpty();
        ExchangeCredentialsEntity credsForBalances = new ExchangeCredentialsEntity();
        credsForBalances.setIsTestnet(false);
        credsForBalances.setApiKeyEncrypted("k");
        credsForBalances.setApiSecretEncrypted("s");
        credsForBalances.setPassphraseEncrypted("p");
        List<ExchangeBalanceDto> liveBalances = liveWithCreds.getBalances(credsForBalances);
        assertThat(liveBalances).hasSize(1);
        assertThat(liveBalances.get(0).asset()).isEqualTo("USDT");
        assertThat(liveBalances.get(0).total()).isEqualByComparingTo("1600.5");
        assertThat(liveBalances.get(0).free()).isEqualByComparingTo("1500.5");
        assertThat(liveBalances.get(0).locked()).isEqualByComparingTo("100");

        // All zero balances -> falls back to super
        assetsJson.set("{\"code\":\"00000\",\"data\":[{\"coin\":\"USDT\",\"available\":\"0\",\"frozen\":\"0\"}]}");
        assertThat(liveWithCreds.getBalances(null)).hasSize(4);

        // Non-00000 code -> falls back to super
        assetsJson.set("{\"code\":\"40001\",\"msg\":\"err\"}");
        assertThat(liveWithCreds.getBalances(null)).hasSize(4);

        // Unreachable server
        server.stop(0);
        server = null;
        assertThat(paperWithCreds.cancelOrder("bg_9", "BTC-USDT", null).status()).isEqualTo(ExchangeOrderStatus.CANCELLED);
        assertThatThrownBy(() -> liveWithCreds.cancelOrder("bg_9", "BTC-USDT", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cancel order failed");
        assertThat(liveWithCreds.getBalances(null)).hasSize(4);
    }
}
