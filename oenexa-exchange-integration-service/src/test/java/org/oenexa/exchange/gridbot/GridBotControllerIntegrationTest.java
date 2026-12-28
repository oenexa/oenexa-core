package org.oenexa.exchange.gridbot;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.connector.venue.BitgetConnector;
import org.oenexa.exchange.gridbot.dto.GridBotSnapshot;
import org.oenexa.exchange.gridbot.engine.GridBotEngineService;
import org.oenexa.exchange.gridbot.persistence.JpaGridBotPersistenceStore;
import org.oenexa.exchange.gridbot.repository.BotEngineStateRepository;
import org.oenexa.exchange.gridbot.repository.GridBotFillRepository;
import org.oenexa.exchange.gridbot.repository.GridBotLevelRepository;
import org.oenexa.exchange.gridbot.repository.GridBotRepository;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("GridBotController & JPA Persistence: Full 24/7 HTTP + H2 Integration Tests")
class GridBotControllerIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private GridBotEngineService botEngine;

    @Autowired
    private BitgetConnector bitgetConnector;

    @Autowired
    private JpaGridBotPersistenceStore jpaPersistenceStore;

    @Autowired
    private GridBotRepository botRepository;

    @Autowired
    private GridBotLevelRepository levelRepository;

    @Autowired
    private GridBotFillRepository fillRepository;

    @Autowired
    private BotEngineStateRepository engineStateRepository;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private String baseUrl() {
        return "http://localhost:" + port + "/api/v1/bots";
    }

    private String authHeader() {
        String token = tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(42L)
                        .uuid(UUID.randomUUID().toString())
                        .email("bot-ops@oenexa.com")
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
        return "Bearer " + token;
    }

    @BeforeEach
    void resetState() {
        botEngine.setKillSwitch(false, "test-setup", "reset");
        for (GridBotSnapshot snap : botEngine.listBots()) {
            botEngine.stopBot(snap.id());
            botEngine.deleteBot(snap.id());
        }
    }

    @Test
    @DisplayName("Given GridBotController and H2 JPA store, When executing full 24/7 lifecycle over HTTP, Then persists bots/fills and handles all error statuses")
    void givenControllerAndJpaStore_whenExecutingFullLifecycleOverHttp_thenPersistsAndHandlesErrors() throws Exception {
        // 1) Public status endpoint
        HttpResponse<String> statusResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/status")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(statusResp.statusCode()).isEqualTo(200);

        // 2) Authenticated circuit-breaker endpoint
        HttpResponse<String> cbResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/circuit-breaker"))
                        .header("Authorization", authHeader()).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(cbResp.statusCode()).isEqualTo(200);
        Map<String, Object> cbBody = objectMapper.readValue(cbResp.body(), new TypeReference<>() {});
        assertThat(cbBody.get("success")).isEqualTo(true);

        // 3) Create validation error (400) & LIVE fail-closed conflict (409)
        HttpResponse<String> badCreate = postJson(baseUrl(), "{\"symbol\":\"\",\"lowerPrice\":100,\"upperPrice\":200,\"totalInvestmentUsdt\":500}");
        assertThat(badCreate.statusCode()).isEqualTo(400);

        HttpResponse<String> liveBlocked = postJson(baseUrl(), "{\"name\":\"Live\",\"symbol\":\"BTC-USDT\",\"lowerPrice\":60000,\"upperPrice\":70000,\"gridCount\":4,\"totalInvestmentUsdt\":500,\"mode\":\"LIVE\"}");
        assertThat(liveBlocked.statusCode()).isEqualTo(409);

        // 4) Create valid PAPER bot (201) around live ETH price -> persisted in H2
        java.math.BigDecimal refEth = bitgetConnector.getPrice("ETH-USDT");
        java.math.BigDecimal lower = refEth.multiply(new java.math.BigDecimal("0.80")).setScale(2, java.math.RoundingMode.HALF_UP);
        java.math.BigDecimal upper = refEth.multiply(new java.math.BigDecimal("1.20")).setScale(2, java.math.RoundingMode.HALF_UP);
        java.math.BigDecimal dipPrice = refEth.multiply(new java.math.BigDecimal("0.82")).setScale(2, java.math.RoundingMode.HALF_UP);
        HttpResponse<String> createResp = postJson(baseUrl(),
                "{\"name\":\"H2 Grid Bot\",\"symbol\":\"ETH-USDT\",\"lowerPrice\":" + lower
                        + ",\"upperPrice\":" + upper
                        + ",\"gridCount\":5,\"totalInvestmentUsdt\":1000,\"mode\":\"PAPER\"}");
        assertThat(createResp.statusCode()).isEqualTo(201);
        Map<String, Object> createdMap = objectMapper.readValue(createResp.body(), new TypeReference<>() {});
        @SuppressWarnings("unchecked")
        Map<String, Object> botData = (Map<String, Object>) createdMap.get("data");
        String botId = String.valueOf(botData.get("id"));

        assertThat(botRepository.findById(botId)).isPresent();
        assertThat(levelRepository.findByBotIdOrderByLevelIndexAsc(botId)).hasSize(5);

        // 5) List & Get bot (+ 404 on unknown)
        HttpResponse<String> listResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl())).header("Authorization", authHeader()).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(listResp.statusCode()).isEqualTo(200);

        HttpResponse<String> getResp = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/" + botId)).header("Authorization", authHeader()).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(getResp.statusCode()).isEqualTo(200);

        HttpResponse<String> getMissing = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/missing-id")).header("Authorization", authHeader()).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(getMissing.statusCode()).isEqualTo(404);

        // 6) Start, Tick (with and without body), Reconcile -> fills persisted in H2!
        assertThat(postJson(baseUrl() + "/" + botId + "/start", "").statusCode()).isEqualTo(200);
        assertThat(postJson(baseUrl() + "/missing-id/start", "").statusCode()).isEqualTo(404);

        HttpResponse<String> tickBuy = postJson(baseUrl() + "/" + botId + "/tick", "{\"simulatedPrice\":" + dipPrice + "}");
        assertThat(tickBuy.statusCode()).isEqualTo(200);
        assertThat(fillRepository.findTop50ByBotIdOrderByExecutedAtDesc(botId)).isNotEmpty();

        HttpResponse<String> tickNoBody = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/" + botId + "/tick"))
                        .header("Authorization", authHeader()).POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(tickNoBody.statusCode()).isEqualTo(200);

        assertThat(postJson(baseUrl() + "/" + botId + "/tick", "{}").statusCode()).isEqualTo(200);
        assertThat(postJson(baseUrl() + "/missing-id/tick", "{\"simulatedPrice\":2100}").statusCode()).isEqualTo(400);

        assertThat(postJson(baseUrl() + "/" + botId + "/reconcile", "").statusCode()).isEqualTo(200);
        assertThat(postJson(baseUrl() + "/missing-id/reconcile", "").statusCode()).isEqualTo(404);

        // 7) Verify real JPA loadAllBots & loadEngineState round-trip
        assertThat(jpaPersistenceStore.loadAllBots()).hasSize(1);
        assertThat(jpaPersistenceStore.loadAllBots().get(0).recentFills()).isNotEmpty();
        assertThat(engineStateRepository.findById(GridBotEngineService.ENGINE_STATE_KEY)).isPresent();

        // 8) Delete while RUNNING returns 409 Conflict
        HttpResponse<String> deleteRunning = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/" + botId))
                        .header("Authorization", authHeader()).DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(deleteRunning.statusCode()).isEqualTo(409);

        // 9) Pause, Stop, and 404 paths
        assertThat(postJson(baseUrl() + "/" + botId + "/pause", "").statusCode()).isEqualTo(200);
        assertThat(postJson(baseUrl() + "/missing-id/pause", "").statusCode()).isEqualTo(404);
        assertThat(postJson(baseUrl() + "/" + botId + "/stop", "").statusCode()).isEqualTo(200);
        assertThat(postJson(baseUrl() + "/missing-id/stop", "").statusCode()).isEqualTo(404);

        // 10) Kill-Switch endpoints (no body -> active=true, explicit body with actor/reason -> active=false)
        HttpResponse<String> ksOn = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/kill-switch"))
                        .header("Authorization", authHeader()).POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(ksOn.statusCode()).isEqualTo(200);
        assertThat(postJson(baseUrl() + "/" + botId + "/start", "").statusCode()).isEqualTo(409);

        HttpResponse<String> ksOff = postJson(baseUrl() + "/kill-switch",
                "{\"active\":false,\"actor\":\"ops-admin\",\"reason\":\"verified safe\"}");
        assertThat(ksOff.statusCode()).isEqualTo(200);
        assertThat(postJson(baseUrl() + "/kill-switch", "{\"active\":true}").statusCode()).isEqualTo(200);
        assertThat(postJson(baseUrl() + "/kill-switch", "{\"active\":false}").statusCode()).isEqualTo(200);

        // 11) Delete stopped bot (200) and delete missing (404)
        HttpResponse<String> deleteOk = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/" + botId))
                        .header("Authorization", authHeader()).DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(deleteOk.statusCode()).isEqualTo(200);
        assertThat(botRepository.findById(botId)).isEmpty();

        HttpResponse<String> deleteMissing = httpClient.send(
                HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/missing-id"))
                        .header("Authorization", authHeader()).DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(deleteMissing.statusCode()).isEqualTo(404);
    }

    private HttpResponse<String> postJson(String url, String json) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Authorization", authHeader());
        if (json == null || json.isEmpty()) {
            builder.POST(HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json));
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
