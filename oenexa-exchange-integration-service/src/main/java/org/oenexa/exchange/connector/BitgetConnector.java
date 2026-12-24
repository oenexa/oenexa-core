package org.oenexa.exchange.connector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.exchange.dto.ExchangeBalanceDto;
import org.oenexa.exchange.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.entity.ExchangeId;
import org.oenexa.exchange.entity.ExchangeOrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bitget Spot v2 API connector supporting:
 * - Live public Spot market tickers (/api/v2/spot/market/tickers)
 * - Official Bitget v2 HMAC-SHA256 request signing (ACCESS-KEY / ACCESS-SIGN / ACCESS-TIMESTAMP / ACCESS-PASSPHRASE)
 * - Safe Demo / Paper trading mode by default (paptrading: 1 / simulated fills)
 * - Fail-closed live order execution requiring explicit BITGET_LIVE_TRADING_ENABLED=true and env/stored credentials.
 */
@Component
public class BitgetConnector extends AbstractExchangeConnector {

    private static final Logger log = LoggerFactory.getLogger(BitgetConnector.class);
    @Value("${oenexa.bitget.base-url:${BITGET_BASE_URL:https://api.bitget.com}}")
    private String bitgetBaseUrl = System.getenv().getOrDefault("BITGET_BASE_URL", "https://api.bitget.com");
    private static final HttpClient BITGET_HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final String envApiKey;
    private final String envApiSecret;
    private final String envPassphrase;
    private final boolean demoModeDefault;
    private final boolean liveTradingEnabled;

    public BitgetConnector() {
        this(
                System.getenv().getOrDefault("BITGET_API_KEY", ""),
                System.getenv().getOrDefault("BITGET_API_SECRET", ""),
                System.getenv().getOrDefault("BITGET_PASSPHRASE", ""),
                !"false".equalsIgnoreCase(System.getenv().getOrDefault("BITGET_DEMO_MODE", "true")),
                "true".equalsIgnoreCase(System.getenv().getOrDefault("BITGET_LIVE_TRADING_ENABLED", "false"))
        );
    }

    @Autowired
    public BitgetConnector(
            @Value("${oenexa.bitget.api-key:${BITGET_API_KEY:}}") String envApiKey,
            @Value("${oenexa.bitget.api-secret:${BITGET_API_SECRET:}}") String envApiSecret,
            @Value("${oenexa.bitget.passphrase:${BITGET_PASSPHRASE:}}") String envPassphrase,
            @Value("${oenexa.bitget.demo-mode:${BITGET_DEMO_MODE:true}}") boolean demoModeDefault,
            @Value("${oenexa.bitget.live-trading-enabled:${BITGET_LIVE_TRADING_ENABLED:false}}") boolean liveTradingEnabled
    ) {
        super(ExchangeId.BITGET, "Bitget Spot v2", BigDecimal.ZERO, 28);
        this.envApiKey = envApiKey != null ? envApiKey.trim() : "";
        this.envApiSecret = envApiSecret != null ? envApiSecret.trim() : "";
        this.envPassphrase = envPassphrase != null ? envPassphrase.trim() : "";
        this.demoModeDefault = demoModeDefault;
        this.liveTradingEnabled = liveTradingEnabled;
    }

    public boolean isApiKeyConfigured() {
        return !envApiKey.isBlank() && !envApiSecret.isBlank() && !envPassphrase.isBlank();
    }

    public boolean isDemoModeDefault() {
        return demoModeDefault;
    }

    public boolean isLiveTradingEnabled() {
        return liveTradingEnabled && isApiKeyConfigured();
    }

    /**
     * Bitget v2 signature: Base64(HMAC-SHA256(timestamp + UPPER(method) + requestPath + body, secretKey)).
     */
    public static String signRequest(
            String timestampMs,
            String method,
            String requestPath,
            String body,
            String secretKey
    ) {
        try {
            String preHash = timestampMs + method.toUpperCase() + requestPath + (body != null ? body : "");
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(preHash.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(rawHmac);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute Bitget HMAC-SHA256 signature", e);
        }
    }

    public static String toBitgetSymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return "BTCUSDT";
        }
        return symbol.trim().toUpperCase().replace("-", "").replace("_", "").replace("/", "");
    }

    @Override
    public BigDecimal getPrice(String symbol) {
        String bgSymbol = toBitgetSymbol(symbol);
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(bitgetBaseUrl + "/api/v2/spot/market/tickers?symbol=" + bgSymbol))
                    .timeout(Duration.ofMillis(2000))
                    .GET()
                    .build();
            HttpResponse<String> resp = BITGET_HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                JsonNode root = MAPPER.readTree(resp.body());
                JsonNode data = root.path("data");
                if (data.isArray() && !data.isEmpty()) {
                    String lastPr = data.get(0).path("lastPr").asText("");
                    if (!lastPr.isBlank()) {
                        BigDecimal live = new BigDecimal(lastPr);
                        if (live.compareTo(BigDecimal.ZERO) > 0) {
                            return live.setScale(4, RoundingMode.HALF_UP);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Bitget live ticker lookup fallback for {}: {}", bgSymbol, e.getMessage());
        }
        return super.getPrice(symbol);
    }

    @Override
    public ExchangeOrderResponseDto placeOrder(ExchangeOrderRequestDto request, ExchangeCredentialsEntity credentials) {
        boolean paperMode = demoModeDefault || (credentials != null && Boolean.TRUE.equals(credentials.getIsTestnet()));
        String apiKey = resolveApiKey(credentials);
        String apiSecret = resolveApiSecret(credentials);
        String passphrase = resolvePassphrase(credentials);

        if (!paperMode && !liveTradingEnabled) {
            throw new IllegalStateException(
                    "Bitget live trading is fail-closed. Set BITGET_LIVE_TRADING_ENABLED=true or use Demo/Paper mode."
            );
        }

        if (apiKey.isBlank() || apiSecret.isBlank() || passphrase.isBlank()) {
            if (!paperMode) {
                throw new IllegalStateException(
                        "BITGET_API_KEY, BITGET_API_SECRET, and BITGET_PASSPHRASE are required for live Bitget orders."
                );
            }
            return simulatePaperOrder(request);
        }

        try {
            String path = "/api/v2/spot/trade/place-order";
            String clientOid = (request.clientOrderId() != null && !request.clientOrderId().isBlank())
                    ? request.clientOrderId()
                    : "onx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("symbol", toBitgetSymbol(request.symbol()));
            payload.put("side", request.side().name().toLowerCase());
            payload.put("orderType", request.orderType().name().toLowerCase());
            payload.put("force", "gtc");
            payload.put("size", request.quantity().stripTrailingZeros().toPlainString());
            if (request.price() != null && request.price().compareTo(BigDecimal.ZERO) > 0) {
                payload.put("price", request.price().stripTrailingZeros().toPlainString());
            }
            payload.put("clientOid", clientOid);

            String bodyJson = MAPPER.writeValueAsString(payload);
            JsonNode root = sendSignedRequest("POST", path, bodyJson, apiKey, apiSecret, passphrase, paperMode);
            String code = root.path("code").asText("");
            if (!"00000".equals(code)) {
                throw new IllegalStateException("Bitget order rejected (" + code + "): " + root.path("msg").asText("unknown"));
            }
            String orderId = root.path("data").path("orderId").asText("bg_" + UUID.randomUUID());
            BigDecimal execPrice = request.price() != null ? request.price() : getPrice(request.symbol());

            return new ExchangeOrderResponseDto(
                    clientOid,
                    orderId,
                    ExchangeId.BITGET,
                    request.symbol(),
                    request.side(),
                    request.orderType(),
                    ExchangeOrderStatus.NEW,
                    execPrice,
                    request.quantity(),
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    execPrice,
                    BigDecimal.ZERO,
                    paperMode ? "Bitget Demo order accepted" : "Bitget Spot order accepted",
                    Instant.now()
            );
        } catch (IllegalStateException ise) {
            throw ise;
        } catch (Exception e) {
            if (paperMode) {
                log.debug("Bitget demo API unreachable, using local paper fill: {}", e.getMessage());
                return simulatePaperOrder(request);
            }
            throw new IllegalStateException("Bitget order submission failed: " + e.getMessage(), e);
        }
    }

    @Override
    public ExchangeOrderResponseDto cancelOrder(String exchangeOrderId, String symbol, ExchangeCredentialsEntity credentials) {
        boolean paperMode = demoModeDefault || (credentials != null && Boolean.TRUE.equals(credentials.getIsTestnet()));
        String apiKey = resolveApiKey(credentials);
        String apiSecret = resolveApiSecret(credentials);
        String passphrase = resolvePassphrase(credentials);

        if (!apiKey.isBlank() && !apiSecret.isBlank() && !passphrase.isBlank() && (!paperMode || exchangeOrderId.startsWith("bg_"))) {
            try {
                String path = "/api/v2/spot/trade/cancel-order";
                String bodyJson = MAPPER.writeValueAsString(Map.of(
                        "symbol", toBitgetSymbol(symbol),
                        "orderId", exchangeOrderId
                ));
                sendSignedRequest("POST", path, bodyJson, apiKey, apiSecret, passphrase, paperMode);
            } catch (Exception e) {
                if (!paperMode) {
                    throw new IllegalStateException("Bitget cancel order failed: " + e.getMessage(), e);
                }
            }
        }
        return super.cancelOrder(exchangeOrderId, symbol, credentials);
    }

    @Override
    public List<ExchangeBalanceDto> getBalances(ExchangeCredentialsEntity credentials) {
        boolean paperMode = demoModeDefault || (credentials != null && Boolean.TRUE.equals(credentials.getIsTestnet()));
        String apiKey = resolveApiKey(credentials);
        String apiSecret = resolveApiSecret(credentials);
        String passphrase = resolvePassphrase(credentials);

        if (apiKey.isBlank() || apiSecret.isBlank() || passphrase.isBlank()) {
            return super.getBalances(credentials);
        }

        try {
            JsonNode root = sendSignedRequest(
                    "GET",
                    "/api/v2/spot/account/assets",
                    "",
                    apiKey,
                    apiSecret,
                    passphrase,
                    paperMode
            );
            if ("00000".equals(root.path("code").asText(""))) {
                List<ExchangeBalanceDto> balances = new ArrayList<>();
                for (JsonNode item : root.path("data")) {
                    BigDecimal avail = new BigDecimal(item.path("available").asText("0"));
                    BigDecimal frozen = new BigDecimal(item.path("frozen").asText("0"));
                    if (avail.add(frozen).compareTo(BigDecimal.ZERO) > 0) {
                        balances.add(new ExchangeBalanceDto(
                                ExchangeId.BITGET,
                                item.path("coin").asText("USDT"),
                                avail,
                                frozen,
                                avail.add(frozen)
                        ));
                    }
                }
                if (!balances.isEmpty()) {
                    return balances;
                }
            }
        } catch (Exception e) {
            log.debug("Bitget balance fetch fallback: {}", e.getMessage());
        }
        return super.getBalances(credentials);
    }

    private ExchangeOrderResponseDto simulatePaperOrder(ExchangeOrderRequestDto request) {
        BigDecimal execPrice = request.price() != null && request.price().compareTo(BigDecimal.ZERO) > 0
                ? request.price()
                : getPrice(request.symbol());
        BigDecimal quoteQty = execPrice.multiply(request.quantity()).setScale(4, RoundingMode.HALF_UP);
        String clientOid = (request.clientOrderId() != null && !request.clientOrderId().isBlank())
                ? request.clientOrderId()
                : "paper_" + UUID.randomUUID().toString().substring(0, 10);
        return new ExchangeOrderResponseDto(
                clientOid,
                "paper_bg_" + UUID.randomUUID().toString().substring(0, 12),
                ExchangeId.BITGET,
                request.symbol(),
                request.side(),
                request.orderType(),
                ExchangeOrderStatus.FILLED,
                execPrice,
                request.quantity(),
                request.quantity(),
                quoteQty,
                execPrice,
                BigDecimal.ZERO,
                "Bitget Paper/Demo simulated fill",
                Instant.now()
        );
    }

    private JsonNode sendSignedRequest(
            String method,
            String requestPath,
            String body,
            String apiKey,
            String apiSecret,
            String passphrase,
            boolean paperMode
    ) throws Exception {
        String ts = String.valueOf(System.currentTimeMillis());
        String sign = signRequest(ts, method, requestPath, body, apiSecret);

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(bitgetBaseUrl + requestPath))
                .timeout(Duration.ofSeconds(5))
                .header("ACCESS-KEY", apiKey)
                .header("ACCESS-SIGN", sign)
                .header("ACCESS-TIMESTAMP", ts)
                .header("ACCESS-PASSPHRASE", passphrase)
                .header("Content-Type", "application/json")
                .header("locale", "en-US");

        if (paperMode) {
            builder.header("paptrading", "1");
        }

        if ("POST".equalsIgnoreCase(method)) {
            builder.POST(HttpRequest.BodyPublishers.ofString(body != null ? body : ""));
        } else {
            builder.GET();
        }

        HttpResponse<String> response = BITGET_HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        return MAPPER.readTree(response.body());
    }

    private String resolveApiKey(ExchangeCredentialsEntity credentials) {
        if (credentials != null && credentials.getApiKeyEncrypted() != null && !credentials.getApiKeyEncrypted().isBlank()) {
            return credentials.getApiKeyEncrypted().trim();
        }
        return envApiKey;
    }

    private String resolveApiSecret(ExchangeCredentialsEntity credentials) {
        if (credentials != null && credentials.getApiSecretEncrypted() != null && !credentials.getApiSecretEncrypted().isBlank()) {
            return credentials.getApiSecretEncrypted().trim();
        }
        return envApiSecret;
    }

    private String resolvePassphrase(ExchangeCredentialsEntity credentials) {
        if (credentials != null && credentials.getPassphraseEncrypted() != null && !credentials.getPassphraseEncrypted().isBlank()) {
            return credentials.getPassphraseEncrypted().trim();
        }
        return envPassphrase;
    }
}
